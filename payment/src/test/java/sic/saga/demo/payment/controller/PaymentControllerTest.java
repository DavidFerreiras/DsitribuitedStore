package sic.saga.demo.payment.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Payments and refunds through the API. The setup scripts recreate the tables before each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Sql({"file:./setup-master/01-model.sql", "file:./setup-master/02-populate.sql"})
class PaymentControllerTest {

  private static final String CARD = "5115-5134-5964-0280";         // limit 1500
  private static final String OTHER_CARD = "4003-9410-7938-2960";   // limit 500
  private static final String CARD_LIMIT_100 = "5112-4872-3228-9994";

  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void dbProps(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", postgres::getJdbcUrl);
    r.add("spring.datasource.username", postgres::getUsername);
    r.add("spring.datasource.password", postgres::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Value("${app.api-key}") String apiKey;
  @Value("${app.api-key-header}") String apiKeyHeader;

  private final String tx = UUID.randomUUID().toString();

  private void call(String operation, String card, String amount, String issuer, int expectedStatus) throws Exception {
    String body = String.format("{\"cardid\":\"%s\",\"amount\":%s,\"issuer\":\"%s\",\"transaction\":\"%s\"}", card, amount, issuer, tx);
    mvc.perform(post("/payment-service/" + operation)
        .header(apiKeyHeader, apiKey)
        .contentType(MediaType.APPLICATION_JSON)
        .content(body))
        .andExpect(status().is(expectedStatus));
  }

  /** Amounts stored for this transaction: a refund is a negative payment. */
  private List<BigDecimal> stored() {
    return jdbc.queryForList("select amount from payment where transaction = ? order by id", BigDecimal.class, tx);
  }

  @Test
  void aPaymentIsStored() throws Exception {
    call("pay", CARD, "30.00", "SIC", 200);
    assertThat(stored()).containsExactly(new BigDecimal("30.00"));
  }

  @Test
  void theSameTransactionIsNotPaidTwice() throws Exception {
    call("pay", CARD, "30.00", "SIC", 200);
    call("pay", CARD, "30.00", "SIC", 400);
    assertThat(stored()).hasSize(1);
  }

  @Test
  void anUnknownCardIsRefused() throws Exception {
    call("pay", "0000-0000-0000-0000", "30.00", "SIC", 400);
    call("refund", "0000-0000-0000-0000", "30.00", "SIC", 400);
  }

  @Test
  void aPaymentAboveTheLimitOfTheCardIsRefused() throws Exception {
    call("pay", CARD_LIMIT_100, "150.00", "SIC", 400);
    assertThat(stored()).isEmpty();
  }

  @Test
  void aMatchingRefundIsAcceptedEvenIfTheAmountIsWrittenDifferently() throws Exception {
    call("pay", CARD, "30.00", "SIC", 200);
    call("refund", CARD, "30.0", "SIC", 200);
    assertThat(stored()).containsExactly(new BigDecimal("30.00"), new BigDecimal("-30.00"));
  }

  @Test
  void aRefundThatDoesNotMatchThePaymentIsRefused() throws Exception {
    call("pay", CARD, "30.00", "SIC", 200);
    call("refund", OTHER_CARD, "30.00", "SIC", 400);
    call("refund", CARD, "29.99", "SIC", 400);
    call("refund", CARD, "30.00", "OTHER", 400);
    assertThat(stored()).hasSize(1);
  }

  @Test
  void aPaymentIsRefundedOnlyOnce() throws Exception {
    call("pay", CARD, "30.00", "SIC", 200);
    call("refund", CARD, "30.00", "SIC", 200);
    call("refund", CARD, "30.00", "SIC", 400);
    assertThat(stored()).hasSize(2);
  }

  /** The order service relies on this answer when it doesn't know if the payment was made. */
  @Test
  void aRefundWithoutPaymentIsRefused() throws Exception {
    call("refund", CARD, "30.00", "SIC", 400);
    assertThat(stored()).isEmpty();
  }

  @Test
  void onlyTheHealthCheckWorksWithoutApiKey() throws Exception {
    mvc.perform(get("/payment-service/healthy")).andExpect(status().isOk());
    mvc.perform(post("/payment-service/pay").contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
  }
}
