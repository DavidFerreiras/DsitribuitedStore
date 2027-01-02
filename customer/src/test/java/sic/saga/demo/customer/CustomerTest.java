package sic.saga.demo.customer;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import sic.saga.demo.customer.messaging.CustomerEvent;
import sic.saga.demo.customer.service.CustomerService;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class CustomerTest {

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
  @Autowired CustomerService service;

  @BeforeEach
  void setUp() throws Exception {
    jdbc.execute("DROP TABLE IF EXISTS customers");
    jdbc.execute(new String(Files.readAllBytes(Paths.get("setup-master/V1__01-model.sql")), "UTF-8"));
  }

  private ResultActions register(String email, String password, String nif) throws Exception {
    return mvc.perform(post("/customer-service/register").contentType(MediaType.APPLICATION_JSON).content(
        "{\"name\":\"Ana Silva\",\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"nif\":\"" + nif + "\"}"));
  }

  private ResultActions login(String email, String password) throws Exception {
    return mvc.perform(post("/customer-service/login").contentType(MediaType.APPLICATION_JSON)
        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
  }

  private void fromStore(String store, String nif, String email) {
    service.onCustomerRegistered(new CustomerEvent(store, nif, "Rui Costa", email, null, null, Instant.now()));
  }

  @Test
  void aCustomerRegistersAndSignsIn() throws Exception {
    register("Ana@Example.com", "password-1", "200000001").andExpect(status().isCreated())
        .andExpect(content().string(not(containsString("$2a$"))));
    String session = login("ana@example.COM", "password-1").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

    mvc.perform(get("/customer-service/me").header("Authorization", "Bearer " + JsonPath.read(session, "$.token")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("ana@example.com"));
    assertThat(jdbc.queryForObject("SELECT password_hash FROM customers", String.class)).startsWith("$2a$");
  }

  @Test
  void wrongCredentialsGetTheSameAnswer() throws Exception {
    register("ana@example.com", "password-1", "");
    fromStore("ST-001", "200000002", "rui@example.com");
    String wrongPassword = login("ana@example.com", "password-2").andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
    String unknown = login("nobody@example.com", "password-1").andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
    String withoutAccount = login("rui@example.com", "").andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
    assertThat(unknown).isEqualTo(wrongPassword).isEqualTo(withoutAccount);
  }

  @Test
  void aTokenThatWasChangedIsRefused() throws Exception {
    String token = JsonPath.read(register("ana@example.com", "password-1", "").andReturn().getResponse().getContentAsString(), "$.token");
    mvc.perform(get("/customer-service/me")).andExpect(status().isUnauthorized());
    mvc.perform(get("/customer-service/me").header("Authorization", "Bearer " + token.substring(0, token.length() - 4) + "AAAA"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void invalidDataIsRefused() throws Exception {
    register("ana", "password-1", "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL"));
    register("ana@example.com", "short", "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));
    register("ana@example.com", "password-1", "123").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_NIF"));
  }

  @Test
  void anEmailOrNifIsRegisteredOnlyOnce() throws Exception {
    register("ana@example.com", "password-1", "200000001").andExpect(status().isCreated());
    register("ana@example.com", "password-2", "200000001").andExpect(status().isConflict());
    register("other@example.com", "password-2", "200000001").andExpect(status().isConflict());
    login("ana@example.com", "password-1").andExpect(status().isOk());
  }

  @Test
  void aCustomerOfAStoreOpensAnOnlineAccountOnlyWithTheSameNif() throws Exception {
    fromStore("ST-001", "200000002", "Rui@example.com");
    register("rui@example.com", "password-1", "").andExpect(status().isConflict());
    register("rui@example.com", "password-1", "200000009").andExpect(status().isConflict());
    register("rui@example.com", "password-1", "200000002").andExpect(status().isCreated())
        .andExpect(jsonPath("$.customer.registeredAt").value("ST-001"));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(1);
  }

  @Test
  void headquartersSeesTheCustomersOfAllStoresOnce() throws Exception {
    register("ana@example.com", "password-1", "200000001");
    fromStore("ST-001", "200000002", "rui@example.com");
    fromStore("ST-002", "200000002", "rui@example.com");
    fromStore("ST-002", "200000001", "another@example.com");
    fromStore("ST-002", "200000003", null);

    mvc.perform(get("/customer-service/customers").header("X-API-KEY", "test-key"))
        .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)))
        .andExpect(content().string(not(containsString("password"))));
    mvc.perform(get("/customer-service/customers")).andExpect(status().isUnauthorized());
  }
}
