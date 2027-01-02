package sic.saga.demo.store.service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import sic.saga.demo.store.config.StoreProperties;
import sic.saga.demo.store.exception.StoreException;
import sic.saga.demo.store.messaging.StockEvent;
import sic.saga.demo.store.model.InventoryMovement;
import sic.saga.demo.store.model.SaleRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The stock of a store, without broker. The seed has 100 units, 10 of them safety stock. */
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
  @Autowired StoreProperties properties;
  @Autowired Flyway flyway;

  private final UUID tx = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    flyway.clean();
    flyway.migrate();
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
    sell(tx, 3);
    sell(tx, 3);
    assertThat(stock()).isEqualByComparingTo("97");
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
