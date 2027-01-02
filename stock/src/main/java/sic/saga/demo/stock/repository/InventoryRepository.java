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
package sic.saga.demo.stock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sic.saga.demo.stock.entity.Inventory;
import sic.saga.demo.stock.entity.InventoryId;
import sic.saga.demo.stock.entity.Product;
import sic.saga.demo.stock.entity.Store;

import java.math.BigDecimal;
import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, InventoryId>
{
    @Query("select i from Inventory i join fetch i.store s join fetch i.product p where i.store = :store order by p.sku")
    List<Inventory> findByStore(@Param("store") Store s);

    @Query("select i from Inventory i join fetch i.store s join fetch i.product p where i.product = :product order by s.code")
    List<Inventory> findByProduct(@Param("product") Product p);

    @Query("select i from Inventory i join fetch i.store join fetch i.product p where p.active = true order by p.sku")
    List<Inventory> findAllActive();

    /**
     * Applies a stock level published by its owner. An event older than what we
     * already have changes nothing, so order and repetition don't matter. The price
     * can change without a stock change, so the same version is accepted again.
     */
    @Modifying
    @Query(value = "INSERT INTO retail.inventory AS i (store_id, product_id, qty_on_hand, safety_stock, version, price) "
            + "VALUES (:store, :product, :qty, :safety, :version, CAST(CAST(:price AS TEXT) AS NUMERIC)) "
            + "ON CONFLICT (store_id, product_id) DO UPDATE "
            + "SET qty_on_hand = EXCLUDED.qty_on_hand, safety_stock = EXCLUDED.safety_stock, version = EXCLUDED.version, "
            + "price = COALESCE(EXCLUDED.price, i.price) "
            + "WHERE i.version <= EXCLUDED.version", nativeQuery = true)
    int applyIfNewer(@Param("store") Long store, @Param("product") Long product, @Param("qty") BigDecimal qty,
                     @Param("safety") BigDecimal safety, @Param("version") long version, @Param("price") String price);
}
