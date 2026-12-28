package sic.saga.demo.store.entity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import javax.persistence.EntityManager;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest
@Testcontainers
@ContextConfiguration(classes = sic.saga.demo.store.App.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration.class)
@ActiveProfiles("test")
/*
 * @TestPropertySource(properties = {
 * "spring.flyway.enabled=true",
 * "spring.flyway.locations=filesystem:./setup-master",
 * "spring.flyway.schemas=retail",
 * "spring.flyway.default-schema=retail",
 * "spring.jpa.hibernate.ddl-auto=none",
 * "logging.level.org.flywaydb.core=DEBUG"
 * })
 */
/*
 * @Sql(scripts = {
 * "file:./setup-master/01-model.sql",
 * "file:./setup-master/02-populate.sql"
 * },config = @SqlConfig(
 * transactionMode = SqlConfig.TransactionMode.ISOLATED, // DDL outside test tx
 * encoding = "UTF-8"))
 */
class StoreEntityTest {

  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void dbProps(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", postgres::getJdbcUrl);
    r.add("spring.datasource.username", postgres::getUsername);
    r.add("spring.datasource.password", postgres::getPassword);
  }

  @Autowired
  private EntityManager entityManager;

  // Helper
  Store generateBaseStore() {
    return new Store("code", "name", "address", "phone", "Europe/Lisbon");
  }

  @Test
  void testPersistAndFindStore() {
    // given
    Store s = generateBaseStore();

    // when
    entityManager.persist(s);
    entityManager.flush();
    entityManager.clear();

    // then
    Store found = entityManager.find(Store.class, s.getId());

    assertThat(found).isNotNull();
    assertThat(found.getUpdatedAt()).isNotNull();
    assertThat(found.getCreatedAt()).isNotNull();
    assertThat(found.getId()).isGreaterThan(0);

    assertThat(found.getName()).isEqualTo("name");
    assertThat(found.getAddress()).isEqualTo("address");
    assertThat(found.getPhone()).isEqualTo("phone");
    assertThat(found.getTimezone()).isEqualTo("Europe/Lisbon");

    assertThat(found).isEqualTo(s);
  }

  @Test
  void testDuplication() {
    // given
    Store s = generateBaseStore();
    Store s2 = generateBaseStore();

    // when
    entityManager.persist(s);
    assertThrows(
        javax.persistence.PersistenceException.class,
        () -> {
          entityManager.persist(s2);
        }); // exception
  }

  @Test
  void testUpdate() {
    // given
    Store s = generateBaseStore();
    // when
    entityManager.persist(s);
    Instant i = s.getUpdatedAt();
    s.setName("new name");

    try {
      Thread.sleep(1 * 1000);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
    }
    entityManager.flush();
    entityManager.refresh(s);
  
    Instant i2 = s.getUpdatedAt();

    // then
    assertThat(i).isNotEqualTo(i2);
  }

}
