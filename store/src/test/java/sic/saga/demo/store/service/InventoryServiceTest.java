package sic.saga.demo.store.service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import sic.saga.demo.store.config.StoreProperties;
import sic.saga.demo.store.exception.StoreException;
import sic.saga.demo.store.messaging.StockEvent;
import sic.saga.demo.store.model.Customer;
import sic.saga.demo.store.model.InventoryMovement;
import sic.saga.demo.store.model.SaleRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The stock of a store, without broker. Each test starts with 100 units, 10 of them safety stock. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class InventoryServiceTest {

  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void dbProps(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", postgres::getJdbcUrl);
    r.add("spring.datasource.username", postgres::getUsername);
    r.add("spring.datasource.password", postgres::getPassword);
  }

  @Autowired InventoryService service;
  @Autowired StoreService prices;
  @Autowired CustomerService customers;
  @Autowired StoreProperties properties;
  @Autowired Flyway flyway;
  @Autowired JdbcTemplate jdbc;

  private final UUID tx = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    flyway.clean();
    flyway.migrate();
    // The data has past sales, chosen at random
    jdbc.update("UPDATE retail.inventory SET qty_on_hand = 100");
    jdbc.update("UPDATE retail.stock_movements SET published_at = now()");
    properties.setLocationType(StoreProperties.LocationType.STORE);
  }

  private BigDecimal stock() {
    return service.levels(Collections.singletonList("P0001")).get(0).getQtyOnHand();
  }

  private void sell(UUID saleId, int quantity) {
    service.sell(new SaleRequest(saleId, Collections.singletonList(new SaleRequest.Item("P0001", new BigDecimal(quantity)))));
  }

  @Test
  void aSaleIsWaitingToBeSynchronised() {
    sell(tx, 3);
    assertThat(stock()).isEqualByComparingTo("97");

    List<StockEvent> events = new ArrayList<>(service.unpublishedEvents().values());
    assertThat(events).hasSize(1);
    assertThat(events.get(0).getMovement().getQtyDelta()).isEqualByComparingTo("-3");
    assertThat(events.get(0).getStock().get(0).getQtyOnHand()).isEqualByComparingTo("97");

    service.markPublished(service.unpublishedEvents().keySet().iterator().next());
    assertThat(service.unpublishedEvents()).isEmpty();
  }

  @Test
  void aRepeatedSaleCountsOnce() {
    int before = count("sales");
    sell(tx, 3);
    sell(tx, 3);
    assertThat(stock()).isEqualByComparingTo("97");
    assertThat(count("sales")).isEqualTo(before + 1);
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM retail." + table, Integer.class);
  }

  @Test
  void aSaleIsRecordedWithItsItemsPaymentAndMovement() {
    Integer lastNumber = jdbc.queryForObject("SELECT max(sale_number) FROM retail.sales JOIN retail.stores USING (store_id) WHERE code = 'ST-001'", Integer.class);
    SaleRequest sale = new SaleRequest(tx, Collections.singletonList(new SaleRequest.Item("P0001", new BigDecimal(3))));
    sale.setCustomerId(1L);
    sale.setPaymentMethod(SaleRequest.PaymentMethod.CARD);
    service.sell(sale);

    Map<String, Object> row = jdbc.queryForMap("SELECT s.*, i.unit_price, i.line_total, p.amount, p.method::text AS method, s.channel::text AS channel, s.status::text AS status "
        + "FROM retail.stock_movements m JOIN retail.sales s ON s.sale_id = m.ref_sale_id "
        + "JOIN retail.sale_items i ON i.sale_id = s.sale_id AND i.product_id = m.product_id "
        + "JOIN retail.payments p ON p.sale_id = s.sale_id WHERE m.transaction_id = ?", tx);
    // 3 x 9.99 plus 23% VAT
    assertThat(row).containsEntry("unit_price", new BigDecimal("9.99"))
        .containsEntry("total_gross", new BigDecimal("29.97"))
        .containsEntry("total_tax", new BigDecimal("6.89"))
        .containsEntry("total_net", new BigDecimal("36.86"))
        .containsEntry("line_total", new BigDecimal("36.86"))
        .containsEntry("amount", new BigDecimal("36.86"))
        .containsEntry("method", "CARD")
        .containsEntry("customer_id", 1L);
    assertThat(((Number) row.get("sale_number")).intValue()).isEqualTo(lastNumber + 1);
  }

  @Test
  void aSaleWithoutStockOrWithAnUnknownCustomerLeavesNothing() {
    int before = count("sales") + count("sale_items") + count("payments") + count("stock_movements");
    assertThatThrownBy(() -> sell(tx, 101)).isInstanceOf(StoreException.class);
    SaleRequest unknown = new SaleRequest(tx, Collections.singletonList(new SaleRequest.Item("P0001", BigDecimal.ONE)));
    unknown.setCustomerId(999999L);
    assertThatThrownBy(() -> service.sell(unknown)).isInstanceOf(StoreException.class);
    assertThat(count("sales") + count("sale_items") + count("payments") + count("stock_movements")).isEqualTo(before);
  }

  @Test
  void aCustomerRegisteredAtTheStoreCanBuyAndWaitsToBeSynchronised() {
    jdbc.update("UPDATE retail.customers SET published_at = now()");
    Customer rui = customers.register(new Customer(null, "299999999", "Rui Costa", "Rui.Costa@Example.com", null, null));
    assertThat(customers.unpublished()).containsOnlyKeys(rui.getCustomerId());
    assertThat(customers.unpublished().get(rui.getCustomerId()).getEmail()).isEqualTo("rui.costa@example.com");

    SaleRequest sale = new SaleRequest(tx, Collections.singletonList(new SaleRequest.Item("P0001", BigDecimal.ONE)));
    sale.setCustomerId(rui.getCustomerId());
    service.sell(sale);

    customers.markPublished(rui.getCustomerId());
    assertThat(customers.unpublished()).isEmpty();
    assertThatThrownBy(() -> customers.register(new Customer(null, "299999999", "Rui", null, null, null))).isInstanceOf(StoreException.class);
  }

  @Test
  void theSnapshotHasThePrices() {
    assertThat(service.snapshot().getStock()).hasSize(12).allMatch(level -> level.getPrice() != null);
  }

  /** ST-002 sells the Basic Tees 5% cheaper than the global price. */
  @Test
  void thePriceOfTheStoreReplacesTheGlobalOne() {
    assertThat(prices.getPrice(prices.getStore("ST-001"), prices.getProduct("P0001")).getAmount()).isEqualByComparingTo("9.99");
    assertThat(prices.getPrice(prices.getStore("ST-002"), prices.getProduct("P0001")).getAmount()).isEqualByComparingTo("9.49");
    assertThat(prices.getPrice(prices.getStore("ST-002"), prices.getProduct("P0005")).getAmount()).isEqualByComparingTo("39.90");
  }

  @Test
  void theSalesThatComeWithTheDataAreSynchronisedToo() {
    jdbc.update("UPDATE retail.stock_movements SET published_at = NULL");
    assertThat(service.unpublishedEvents()).isNotEmpty().hasSizeLessThanOrEqualTo(100);
  }

  @Test
  void aSaleCanUseTheSafetyStockButNotMore() {
    sell(tx, 100);
    assertThatThrownBy(() -> sell(UUID.randomUUID(), 1)).isInstanceOf(StoreException.class);
    assertThat(stock()).isEqualByComparingTo("0");
  }

  @Test
  void headquartersDoesNotSell() {
    properties.setLocationType(StoreProperties.LocationType.HQ);
    assertThatThrownBy(() -> sell(tx, 1)).isInstanceOf(StoreException.class);
  }

  @Test
  void theStockOfAnotherStoreCannotBeChanged() {
    List<InventoryMovement> other = Collections.singletonList(new InventoryMovement("P0001", "ST-002", BigDecimal.ONE));
    assertThatThrownBy(() -> service.adjust(other)).isInstanceOf(StoreException.class);
  }

  @Test
  void aReservationKeepsTheSafetyStock() {
    assertThat(service.reserve(UUID.randomUUID(), "P0001", new BigDecimal(91))).isFalse();
    assertThat(service.reserve(UUID.randomUUID(), "P0001", new BigDecimal(90))).isTrue();
    assertThat(stock()).isEqualByComparingTo("10");
  }

  @Test
  void reserveAndReleaseCanBeRepeated() {
    assertThat(service.reserve(tx, "P0001", BigDecimal.TEN)).isTrue();
    assertThat(service.reserve(tx, "P0001", BigDecimal.TEN)).isTrue();
    assertThat(stock()).isEqualByComparingTo("90");

    service.release(tx, "P0001");
    service.release(tx, "P0001");
    assertThat(stock()).isEqualByComparingTo("100");
    assertThat(service.reserve(tx, "P0001", BigDecimal.TEN)).isFalse();
  }

  @Test
  void aReleaseBeforeItsReservationCancelsIt() {
    service.release(tx, "P0001");
    assertThat(service.reserve(tx, "P0001", BigDecimal.TEN)).isFalse();
    assertThat(stock()).isEqualByComparingTo("100");
  }
}
