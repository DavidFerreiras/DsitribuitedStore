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
import org.junit.jupiter.api.Order;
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

import lombok.extern.slf4j.Slf4j;

@Slf4j
@DataJpaTest
@Testcontainers
@ContextConfiguration(classes = sic.saga.demo.stock.App.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration.class)
@ActiveProfiles("test")
class ProductEntityTest {

  private final String __SKU="sku";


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
    return new Product(__SKU, "name", "description",true);
  }

  @Test
  @Order(2)
  void testPersistAndFind() {
    // given
    Product o = generateBaseProduct();

    // when
    entityManager.persist(o);
    entityManager.flush();
    entityManager.clear();

    // then
    Product found = entityManager.find(Product.class, o.getId());

    assertThat(found).isNotNull();
    assertThat(found.getUpdatedAt()).isNotNull();
    assertThat(found.getCreatedAt()).isNotNull();
    assertThat(found.getId()).isGreaterThan(0);

    assertThat(found.getName()).isEqualTo("name");
    assertThat(found.getDescription()).isEqualTo("description");
    assertThat(found.getSku()).isEqualTo(__SKU);
   
  }
  @Test
  @Order(1)
 void testEqualsAndHash() {
    // given
    Product o = generateBaseProduct();
    Product o1 = generateBaseProduct();

    // then
     assertThat(o1).isEqualTo(o);
     assertThat(o1.hashCode()).isEqualTo(o.hashCode());
 }


  @Test
  @Order(3)
  void testDuplication() {
    // given
    Product o = generateBaseProduct();
    Product o2 = generateBaseProduct();

    // when
    entityManager.persist(o);

    // Then
    assertThrows(
        javax.persistence.PersistenceException.class,
        () -> {
          entityManager.persist(o2);
        }); // exception
  }
 
  @Test
  void testUpdate() {
    // given
    Product o = generateBaseProduct();
    
    // when
    entityManager.persist(o);
    Instant i = o.getUpdatedAt();
    o.setActive(false);

    try {
      Thread.sleep(1 * 1000);
    } catch (InterruptedException ie) {
      Thread.currentThread().interrupt();
    }
    entityManager.flush();
    entityManager.refresh(o);
  
    Instant i2 = o.getUpdatedAt();

    // then
    assertThat(i).isNotEqualTo(i2);

  }

}
