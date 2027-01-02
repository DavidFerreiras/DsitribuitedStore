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
package sic.saga.demo.store.service;

import sic.saga.demo.store.entity.Inventory;
import sic.saga.demo.store.entity.Price;
import sic.saga.demo.store.entity.Store;
import sic.saga.demo.store.entity.Product;

import sic.saga.demo.store.exception.StoreException;
import sic.saga.demo.store.repository.InventoryRepository;
import sic.saga.demo.store.repository.PriceRepository;
import sic.saga.demo.store.repository.StoreRepository;
import sic.saga.demo.store.repository.ProductRepository;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class StoreService {
    //#region Fields
    private Logger __logger = LoggerFactory.getLogger(getClass());

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private PriceRepository priceRepository;
    //#endregion


    public Store getStore(String name) {
        return storeRepository.findByCode(name);
    }

    public Product getProduct(String sku) {
        return productRepository.findBySku(sku);
    }

    public List<Inventory> getInventoryFromStore(Store s) {
        return inventoryRepository.findByStore(s);
    }

    public Price getPrice(Store s, Product p) {
        return findPrice(s, p).orElseThrow(() -> {
            __logger.error("No price available for store {} and product {}", s.getId(), p.getId());
            return new StoreException("No price available for that store and product");
        });
    }

    /** The price of the store replaces the global one. */
    public Optional<Price> findPrice(Store s, Product p) {
        List<Price> lp = priceRepository.findByProductIdAndStoreIdAndEffectiveContains(p.getId(), s.getId(), LocalDate.now());
        if (lp.isEmpty()) {
            lp = priceRepository.findByProductIdAndStoreIsNullAndEffectiveContains(p.getId(), LocalDate.now());
        }
        return lp.stream().findFirst();
    }
}
