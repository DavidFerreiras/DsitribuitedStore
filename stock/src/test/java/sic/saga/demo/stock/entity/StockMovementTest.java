/*
MIT License

Copyright (c) 2025, Nuno Datia, ISEL

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/
package sic.saga.demo.stock.entity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import javax.persistence.EntityManager;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@DataJpaTest
@Testcontainers
@ContextConfiguration(classes = sic.saga.demo.stock.App.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration.class)
@ActiveProfiles("test")
class StockMovementTest {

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
  Product generateBaseProduct() {
    return new Product("sku", "name", "description", true);
  }

  Store generateBaseStore() {
    return new Store("code", "name", "address", "phone", "Europe/Lisbon");
  }

  @Test
  void testPersistAndFind() {
    // given
    Product o = generateBaseProduct();
    Store s = generateBaseStore();

    entityManager.persist(o);
    entityManager.persist(s);
    entityManager.flush();
    entityManager.refresh(o);
    entityManager.refresh(s);

    // when
    StockMovement sm = new StockMovement(s, o, new BigDecimal(1), "BUY");
    entityManager.persist(sm);
    entityManager.refresh(sm);
    entityManager.flush();
    entityManager.clear();

    // then
    StockMovement found = entityManager.find(StockMovement.class, sm.getMovementId());

    assertThat(found).isNotNull();
    assertThat(found.getMovementId()).isGreaterThan(0);

    assertThat(found.getProduct()).isEqualTo(o);
    assertThat(found.getStore()).isEqualTo(s);
  }
}
