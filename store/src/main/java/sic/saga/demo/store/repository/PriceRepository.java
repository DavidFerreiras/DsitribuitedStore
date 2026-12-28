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
package sic.saga.demo.store.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sic.saga.demo.store.entity.Price;

import java.time.LocalDate;
import java.util.List;

public interface PriceRepository extends JpaRepository<Price, Long> {

    @Query(value = "SELECT price_id, product_id, store_id, price, effective FROM retail.prices p where p.product_id =:prid AND p.store_id= :sid AND p.effective @> daterange(:dt, null, '[]');", nativeQuery = true)
    List<Price> findByProductIdAndStoreIdAndEffectiveContains(@Param("prid") Long productId, @Param("sid")  Long storeId, @Param("dt") LocalDate day);

    @Query(value = "SELECT price_id, product_id, store_id, price, effective FROM retail.prices p where store_id is null AND p.product_id =:prid AND p.effective @> daterange(:dt, null, '[]');", nativeQuery = true)
    List<Price> findByProductIdAndStoreIsNullAndEffectiveContains( @Param("prid") Long productId, @Param("dt") LocalDate day);
}