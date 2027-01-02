package sic.saga.demo.order.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.web.client.ResourceAccessException;
import sic.saga.demo.order.model.OrderMessage;
import sic.saga.demo.order.service.Payment.PaymentService;
import sic.saga.demo.order.service.Store.DTO.CatalogProduct;
import sic.saga.demo.order.service.Store.DTO.ReservationResponse;
import sic.saga.demo.order.service.Store.StockService;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Who can order and see the orders, and what is charged. The stock and payment services are simulated. */
@SpringBootTest(properties = {"app.jwt.secret=" + OrderControllerTest.SECRET, "app.saga.recovery-interval-ms=3600000"})
@AutoConfigureMockMvc
@Testcontainers
@Sql("file:./setup-master/01-model.sql")
class OrderControllerTest {

  static final String SECRET = "a-secret-only-for-the-tests-0123456789";

  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void dbProps(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", postgres::getJdbcUrl);
    r.add("spring.datasource.username", postgres::getUsername);
    r.add("spring.datasource.password", postgres::getPassword);
  }

  @MockBean StockService stock;
  @MockBean PaymentService payment;
  @Autowired MockMvc mvc;

  private final String ana = token(UUID.randomUUID(), SECRET, "customer-service", 60);
  private final String rui = token(UUID.randomUUID(), SECRET, "customer-service", 60);

  private static String token(UUID customer, String secret, String issuer, int seconds) {
    return "Bearer " + Jwts.builder().setSubject(customer.toString()).setIssuer(issuer)
        .setExpiration(new Date(System.currentTimeMillis() + seconds * 1000L))
        .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
  }

  @BeforeEach
  void setUp() {
    ReservationResponse reserved = new ReservationResponse();
    reserved.setReserved(true);
    reserved.setAllocations(Collections.emptyList());
    when(stock.product("P0001")).thenReturn(new CatalogProduct("Basic Tee 1", new BigDecimal("12.29")));
    when(stock.reserveStock(anyString(), any())).thenReturn(reserved);
  }

  /** The client says that each unit costs one cent. */
  private org.springframework.test.web.servlet.ResultActions order(String token, String sku, int quantity) throws Exception {
    org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request = post("/order-service/create")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"cardid\":\"5115-5134-5964-0280\",\"itemList\":[{\"sku\":\"" + sku + "\",\"quantity\":" + quantity + ",\"unitPrice\":0.01}]}");
    return mvc.perform(token == null ? request : request.header("Authorization", token));
  }

  @Test
  void thePriceComesFromTheCatalogueAndNotFromTheClient() throws Exception {
    order(ana, "P0001", 3).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("Success"));
    ArgumentCaptor<OrderMessage> paid = ArgumentCaptor.forClass(OrderMessage.class);
    verify(payment).pay(paid.capture(), anyString());
    assertThat(paid.getValue().total()).isEqualByComparingTo("36.87");
  }

  @Test
  void onlyACustomerThatIsSignedInCanOrder() throws Exception {
    order(null, "P0001", 1).andExpect(status().isUnauthorized());
    order("Bearer nonsense", "P0001", 1).andExpect(status().isUnauthorized());
    order(token(UUID.randomUUID(), "another-secret-with-more-than-32-bytes", "customer-service", 60), "P0001", 1).andExpect(status().isUnauthorized());
    order(token(UUID.randomUUID(), SECRET, "someone-else", 60), "P0001", 1).andExpect(status().isUnauthorized());
    order(token(UUID.randomUUID(), SECRET, "customer-service", -1), "P0001", 1).andExpect(status().isUnauthorized());
    verify(stock, never()).reserveStock(anyString(), any());
  }

  @Test
  void eachCustomerSeesOnlyTheirOrders() throws Exception {
    String body = order(ana, "P0001", 2).andReturn().getResponse().getContentAsString();
    String id = com.jayway.jsonpath.JsonPath.read(body, "$.transactionId");

    mvc.perform(get("/order-service/orders").header("Authorization", ana)).andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].total").value(24.58))
        .andExpect(jsonPath("$[0].items[0].name").value("Basic Tee 1"))
        .andExpect(content().string(not(containsString("5115"))));
    mvc.perform(get("/order-service/" + id).header("Authorization", ana)).andExpect(status().isOk());

    mvc.perform(get("/order-service/orders").header("Authorization", rui)).andExpect(jsonPath("$", hasSize(0)));
    mvc.perform(get("/order-service/" + id).header("Authorization", rui)).andExpect(status().isNotFound());
  }

  @Test
  void aRefusedPaymentIsUndone() throws Exception {
    doThrow(new IllegalStateException("refused")).when(payment).pay(any(), anyString());
    order(ana, "P0001", 1).andExpect(status().isConflict()).andExpect(jsonPath("$.status").value("Failed"));
    verify(payment).refund(any(), anyString());
    verify(stock).releaseStock(anyString());
  }

  @Test
  void invalidOrdersAreRefusedBeforeTheSagaStarts() throws Exception {
    order(ana, "NOPE", 1).andExpect(status().isBadRequest());
    order(ana, "P0001", 0).andExpect(status().isBadRequest());
    when(stock.product("P0001")).thenThrow(new ResourceAccessException("down"));
    order(ana, "P0001", 1).andExpect(status().isServiceUnavailable());
    mvc.perform(get("/order-service/orders").header("Authorization", ana)).andExpect(jsonPath("$", hasSize(0)));
  }
}
