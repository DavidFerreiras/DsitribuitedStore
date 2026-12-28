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
package sic.saga.demo.stock.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sic.saga.demo.stock.entity.Inventory;
import sic.saga.demo.stock.repository.InventoryRepository;
import sic.saga.demo.stock.repository.ProductRepository;
import sic.saga.demo.stock.repository.StoreRepository;
import sic.saga.demo.stock.repository.StockMovementRepository;

import sic.saga.demo.stock.entity.Store;
import sic.saga.demo.stock.entity.Product;
import sic.saga.demo.stock.entity.StockMovement;

import java.math.BigDecimal;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * This a simplified version of what an stock service can be.
 */
@Slf4j
@Service
public class StockService {

    @Autowired
    private InventoryRepository _irepo;

    @Autowired
    private ProductRepository _prepo;

    @Autowired
    private StoreRepository _srepo;

    @Autowired
    private StockMovementRepository _smrepo;

    @Transactional
    public List<Inventory> inventoryBySKU(String pSKU) {
        return _irepo.findByProduct(_prepo.findBySku(pSKU));
    }

    @Transactional
    public void stockMovement(String sourceStoreCode, String destinStoreCode, String sku, Double quantity,
            String reason) {
        log.debug("stockMovement: {} units, of {} from {} to {}  ", quantity, sku, sourceStoreCode, destinStoreCode);

        Store src = _srepo.findByCode(sourceStoreCode);
        Store des = _srepo.findByCode(destinStoreCode);
        Product p = _prepo.findBySku(sku);

        // sanity check
        Inventory i = _irepo.findByStoreAndProduct(src, p);
        BigDecimal qnt = new BigDecimal(quantity);
        if (i != null && i.getQtyOnHand().compareTo(qnt) >= 0) {
            // subtract source
            i.setQtyOnHand(i.getQtyOnHand().subtract(qnt));
            i = _irepo.save(i);

            // add on destiny
            Inventory idst = _irepo.findByStoreAndProduct(des, p);
            idst.setQtyOnHand(idst.getQtyOnHand().add(qnt));
            idst = _irepo.save(idst);

            // create the stock movements
            StockMovement m = new StockMovement(src, p, qnt.negate(), reason);
            _smrepo.save(m);

            m = new StockMovement(des, p, qnt, reason);
            _smrepo.save(m);

        } else
            throw new IllegalArgumentException("The quantity available in the source store is not enough.");

    }

}
