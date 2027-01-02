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
import sic.saga.demo.stock.entity.Product;
import sic.saga.demo.stock.entity.StockMovement;
import sic.saga.demo.stock.entity.Store;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long>
{
    List<StockMovement> findByStore(Store s);
    List<StockMovement> findByProduct(Product p);
    StockMovement findByStoreAndProduct(Store s, Product p);
    StockMovement findByReason(String r);

    /** Stores a movement published by a location. A repeated event is ignored. */
    @Modifying
    @Query(value = "INSERT INTO retail.stock_movements "
            + "(store_id, product_id, qty_delta, reason, transaction_id, event_id, created_at) "
            + "VALUES (:store, :product, :delta, :reason, CAST(CAST(:tx AS TEXT) AS UUID), :event, :at) "
            + "ON CONFLICT (event_id) DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("store") Long store, @Param("product") Long product, @Param("delta") BigDecimal delta,
                       @Param("reason") String reason, @Param("tx") String tx, @Param("event") UUID event,
                       @Param("at") Instant at);
}
