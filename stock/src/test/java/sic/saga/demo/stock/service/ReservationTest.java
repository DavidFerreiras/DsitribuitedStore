package sic.saga.demo.stock.service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import sic.saga.demo.stock.config.StockProperties;
import sic.saga.demo.stock.messaging.StockEvent;
import sic.saga.demo.stock.messaging.StockLevel;
import sic.saga.demo.stock.messaging.StoreReply;
import sic.saga.demo.stock.model.ReserveStockRequest;
import sic.saga.demo.stock.model.ReserveStockResult;
import sic.saga.demo.stock.model.StockView;
import sic.saga.demo.stock.service.ContactStore.ContactStoreService;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The rules of ReserveStock, with the answers of the stores simulated. */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class ReservationTest {

  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void dbProps(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", postgres::getJdbcUrl);
    r.add("spring.datasource.username", postgres::getUsername);
    r.add("spring.datasource.password", postgres::getPassword);
  }

  @MockBean ContactStoreService stores;
  @Autowired StockService service;
  @Autowired StockSyncService sync;
  @Autowired ReleaseRelay relay;
  @Autowired StockProperties properties;
  @Autowired Flyway flyway;

  private final UUID tx = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    flyway.clean();
    flyway.migrate();
    properties.setStoreFallback(true);
    when(stores.reserve(anyString(), any(), anyString(), any())).thenReturn(Optional.of(true));
  }

  /** Registers the locations and makes them answer with this stock of each product. */
  private void stock(String sku, int hq, int st1, int st2) {
    sync.onStockEvent(event("HQ", "HQ", sku, hq, 1));
    sync.onStockEvent(event("ST-001", "STORE", sku, st1, 1));
    sync.onStockEvent(event("ST-002", "STORE", sku, st2, 1));
    when(stores.queryAllStores(any(), anyInt())).thenReturn(Arrays.asList(
        new StoreReply("ST-001", true, level(sku, st1, 1)),
        new StoreReply("ST-002", true, level(sku, st2, 1)),
        new StoreReply("HQ", true, level(sku, hq, 1))));
  }

  private static StockEvent event(String code, String type, String sku, int qty, long version) {
    return new StockEvent(code, code, type, level(sku, qty, version), null);
  }

  private static List<StockLevel> level(String sku, int qty, long version) {
    return Collections.singletonList(new StockLevel(sku, sku, new BigDecimal(qty), BigDecimal.ZERO, version, new BigDecimal("9.99")));
  }

  private ReserveStockResult reserve(String... skus) {
    ReserveStockRequest.Item[] items = Arrays.stream(skus)
        .map(s -> new ReserveStockRequest.Item(s, new BigDecimal(5))).toArray(ReserveStockRequest.Item[]::new);
    return service.reserve(new ReserveStockRequest(tx, Arrays.asList(items)));
  }

  private String where(ReserveStockResult result) {
    return result.getAllocations().get(0).getStoreCode();
  }

  @Test
  void headquartersComesFirstEvenWithLessStock() {
    stock("P0001", 5, 50, 90);
    ReserveStockResult result = reserve("P0001");
    assertThat(result.isReserved()).isTrue();
    assertThat(where(result)).isEqualTo("HQ");
  }

  @Test
  void withoutStockAtHeadquartersUsesTheStoreWithMostStock() {
    stock("P0001", 4, 50, 90);
    assertThat(where(reserve("P0001"))).isEqualTo("ST-002");
  }

  @Test
  void storesAreNotUsedWhenTheFallbackIsOff() {
    properties.setStoreFallback(false);
    stock("P0001", 4, 50, 90);
    assertThat(reserve("P0001").isReserved()).isFalse();
    verify(stores, never()).reserve(anyString(), any(), anyString(), any());
  }

  @Test
  void whenAStoreRefusesTriesTheNextOne() {
    stock("P0001", 0, 50, 90);
    when(stores.reserve(eq("ST-002"), any(), anyString(), any())).thenReturn(Optional.of(false));
    assertThat(where(reserve("P0001"))).isEqualTo("ST-001");
  }

  @Test
  void anUnansweredReservationIsReleasedAndTheNextStoreIsTried() {
    stock("P0001", 0, 50, 90);
    when(stores.reserve(eq("ST-002"), any(), anyString(), any())).thenReturn(Optional.empty());
    assertThat(where(reserve("P0001"))).isEqualTo("ST-001");

    relay.releasePending();
    verify(stores).release("ST-002", tx, "P0001");
    verify(stores, never()).release(eq("ST-001"), any(), anyString());
  }

  @Test
  void repeatingATransactionReservesOnce() {
    stock("P0001", 50, 50, 90);
    assertThat(reserve("P0001")).isEqualTo(reserve("P0001"));
    verify(stores, times(1)).reserve(anyString(), any(), anyString(), any());
  }

  @Test
  void ifOneProductIsMissingTheOthersAreReleased() {
    stock("P0001", 50, 50, 90);
    ReserveStockResult result = reserve("P0001", "P0002");
    assertThat(result.isReserved()).isFalse();
    assertThat(result.getAllocations()).isEmpty();

    relay.releasePending();
    verify(stores).release("HQ", tx, "P0001");
  }

  @Test
  void aReleaseIsRetriedUntilTheStoreConfirms() {
    stock("P0001", 50, 50, 90);
    reserve("P0001");
    service.release(tx);
    when(stores.release("HQ", tx, "P0001")).thenReturn(false, true);

    relay.releasePending();
    relay.releasePending();
    relay.releasePending();
    verify(stores, times(2)).release("HQ", tx, "P0001");
    assertThat(service.reservation(tx).getStatus()).isEqualTo("RELEASED");
  }

  @Test
  void aReservationThatArrivesAfterItsReleaseIsRefused() {
    stock("P0001", 50, 50, 90);
    service.release(tx);
    assertThat(reserve("P0001").isReserved()).isFalse();
    verify(stores, never()).reserve(anyString(), any(), anyString(), any());
  }

  @Test
  void aBrokerFailureRejectsTheTransaction() {
    stock("P0001", 50, 50, 90);
    when(stores.queryAllStores(any(), anyInt())).thenThrow(new AmqpConnectException(new java.net.ConnectException()));
    assertThatThrownBy(() -> reserve("P0001")).isInstanceOf(AmqpConnectException.class);
    assertThat(service.reservation(tx).getStatus()).isEqualTo("REJECTED");
  }

  @Test
  void theCatalogueHasThePriceOfHeadquartersWithVat() {
    stock("P0001", 50, 70, 90);
    assertThat(service.catalog()).hasSize(1);
    assertThat(service.catalogProduct("P0001").getPrice()).isEqualByComparingTo("12.29");
    assertThat(service.catalogProduct("P0001").getAvailable()).isEqualByComparingTo("90");

    // A price can change without a stock change
    StockEvent sale = event("HQ", "HQ", "P0001", 50, 1);
    sale.getStock().get(0).setPrice(new BigDecimal("8.00"));
    sync.onStockEvent(sale);
    properties.setStoreFallback(false);
    assertThat(service.catalogProduct("P0001").getPrice()).isEqualByComparingTo("9.84");
    assertThat(service.catalogProduct("P0001").getAvailable()).isEqualByComparingTo("50");
  }

  @Test
  void olderEventsAreIgnored() {
    stock("P0001", 50, 50, 90);
    sync.onStockEvent(event("HQ", "HQ", "P0001", 30, 3));
    sync.onStockEvent(event("HQ", "HQ", "P0001", 40, 2));
    List<StockView> hq = service.stockByStore("HQ", false);
    assertThat(hq).hasSize(1);
    assertThat(hq.get(0).getQtyOnHand()).isEqualByComparingTo("30");
  }
}
