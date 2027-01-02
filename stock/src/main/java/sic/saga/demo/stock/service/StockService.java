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

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import sic.saga.demo.stock.config.StockProperties;
import sic.saga.demo.stock.entity.Inventory;
import sic.saga.demo.stock.entity.Product;
import sic.saga.demo.stock.entity.Reservation;
import sic.saga.demo.stock.entity.ReservationRequest;
import sic.saga.demo.stock.entity.Store;
import sic.saga.demo.stock.exception.ReservationInProgressException;
import sic.saga.demo.stock.messaging.StockLevel;
import sic.saga.demo.stock.messaging.StoreReply;
import sic.saga.demo.stock.model.CatalogProduct;
import sic.saga.demo.stock.model.ReserveStockRequest;
import sic.saga.demo.stock.model.ReserveStockResult;
import sic.saga.demo.stock.model.StockView;
import sic.saga.demo.stock.repository.InventoryRepository;
import sic.saga.demo.stock.repository.ProductRepository;
import sic.saga.demo.stock.repository.StoreRepository;
import sic.saga.demo.stock.service.ContactStore.ContactStoreService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Overview of the stock at every location, and reservation of stock for online
 * orders. This service never changes the stock of a location: it asks the
 * location, which decides.
 */
@Slf4j
@Service
public class StockService {

    /** Headquarters first, then the store with the most stock. */
    private static final Comparator<StockView> RESERVATION_ORDER = Comparator
            .comparing((StockView v) -> !"HQ".equals(v.getLocationType()))
            .thenComparing(StockView::getAvailable, Comparator.reverseOrder())
            .thenComparing(StockView::getStoreCode);

    private final InventoryRepository _irepo;
    private final ProductRepository _prepo;
    private final StoreRepository _srepo;
    private final ReservationLog _reservations;
    private final ContactStoreService _stores;
    private final StockProperties _properties;

    public StockService(InventoryRepository irepo, ProductRepository prepo, StoreRepository srepo,
                        ReservationLog reservations, ContactStoreService stores, StockProperties properties) {
        this._irepo = irepo;
        this._prepo = prepo;
        this._srepo = srepo;
        this._reservations = reservations;
        this._stores = stores;
        this._properties = properties;
    }

    /**
     * GetStockPorProduto. By default returns the last synchronised stock. With
     * {@code live} the stores are asked, and only those that don't answer are
     * reported with the last synchronised value.
     */
    public List<StockView> stockByProduct(String sku, boolean live) {
        List<Inventory> known = _irepo.findByProduct(requireProduct(sku));
        List<StoreReply> replies = live
                ? _stores.queryAllStores(Collections.singletonList(sku), known.size())
                : Collections.emptyList();
        return merge(known, replies);
    }

    /** GetStockPorLoja. See {@link #stockByProduct} for {@code live}. */
    public List<StockView> stockByStore(String storeCode, boolean live) {
        Store store = _srepo.findByCode(storeCode);
        if (store == null) {
            throw new NoSuchElementException("Unknown store " + storeCode);
        }
        List<StoreReply> replies = live
                ? _stores.queryStore(storeCode, Collections.emptyList()).map(Collections::singletonList).orElse(Collections.emptyList())
                : Collections.emptyList();
        return merge(_irepo.findByStore(store), replies);
    }

    /** What is sold online: the products with a price at headquarters. */
    public List<CatalogProduct> catalog() {
        Map<String, List<Inventory>> bySku = _irepo.findAllActive().stream()
                .collect(Collectors.groupingBy(i -> i.getProduct().getSku(), TreeMap::new, Collectors.toList()));
        return bySku.values().stream().map(this::catalogProduct).filter(Objects::nonNull).collect(Collectors.toList());
    }

    public CatalogProduct catalogProduct(String sku) {
        return Optional.ofNullable(catalogProduct(_irepo.findByProduct(requireProduct(sku))))
                .orElseThrow(() -> new NoSuchElementException("Product " + sku + " isn't sold online"));
    }

    private CatalogProduct catalogProduct(List<Inventory> locations) {
        Optional<Inventory> hq = locations.stream().filter(i -> i.getStore().isHeadquarters() && i.getPrice() != null).findFirst();
        if (!hq.isPresent() || !hq.get().getProduct().isActive()) {
            return null;
        }
        Product p = hq.get().getProduct();
        BigDecimal tax = BigDecimal.ONE.add(_properties.getTaxRatePct().movePointLeft(2));
        BigDecimal available = locations.stream()
                .filter(i -> i.getStore().isHeadquarters() || _properties.isStoreFallback())
                .map(i -> i.getQtyOnHand().subtract(i.getSafetyStock()))
                .reduce(BigDecimal.ZERO, BigDecimal::max);
        return new CatalogProduct(p.getSku(), p.getName(), p.getDescription(),
                hq.get().getPrice().multiply(tax).setScale(2, RoundingMode.HALF_UP), available);
    }

    /**
     * ReserveStock. Reserves every product of the order or none. Each product is
     * taken from a single location; different products may come from different ones.
     */
    public ReserveStockResult reserve(ReserveStockRequest request) {
        UUID tx = request.getTransactionId();
        if (tx == null) {
            throw new IllegalArgumentException("transactionId is required");
        }
        Map<String, BigDecimal> quantities = quantitiesBySku(request.getItems());
        Map<String, Product> products = new TreeMap<>();
        quantities.keySet().forEach(sku -> products.put(sku, requireProduct(sku)));

        if (!_reservations.open(tx)) {
            ReserveStockResult previous = reservation(tx);
            if (ReservationRequest.Status.IN_PROGRESS.name().equals(previous.getStatus())) {
                throw new ReservationInProgressException(tx);
            }
            return previous;
        }

        try {
            long deadline = System.currentTimeMillis() + _properties.getReserveDeadlineMs();
            List<StoreReply> replies = _stores.queryAllStores(quantities.keySet(), Math.max(1, (int) _srepo.count()));

            for (Map.Entry<String, BigDecimal> item : quantities.entrySet()) {
                if (!reserveItem(tx, products.get(item.getKey()), item.getValue(), replies, deadline)) {
                    log.info("Transaction {}: {} of {} not available at any location", tx, item.getValue(), item.getKey());
                    _reservations.reject(tx);
                    return reservation(tx);
                }
            }
            if (!_reservations.complete(tx)) {
                log.info("Transaction {} was released while being reserved", tx);
            }
            return reservation(tx);
        } catch (RuntimeException e) {
            _reservations.reject(tx);
            throw e;
        }
    }

    /** Undoes a reservation. The stores are told in the background, until they confirm. */
    public void release(UUID tx) {
        log.info("Release requested for transaction {}", tx);
        _reservations.release(tx);
    }

    public ReserveStockResult reservation(UUID tx) {
        ReservationRequest.Status status = _reservations.status(tx)
                .orElseThrow(() -> new NoSuchElementException("Unknown transaction " + tx));
        boolean reserved = status == ReservationRequest.Status.RESERVED;
        List<ReserveStockResult.Allocation> allocations = !reserved ? Collections.emptyList()
                : _reservations.reserved(tx).stream()
                .map(r -> new ReserveStockResult.Allocation(r.getProduct().getSku(), r.getStore().getCode(), r.getQty()))
                .collect(Collectors.toList());
        return new ReserveStockResult(tx, reserved, status.name(), allocations);
    }

    private boolean reserveItem(UUID tx, Product product, BigDecimal qty, List<StoreReply> replies, long deadline) {
        for (Store store : candidates(product.getSku(), qty, replies)) {
            if (System.currentTimeMillis() > deadline) {
                log.warn("Transaction {}: out of time", tx);
                return false;
            }
            Optional<Reservation> attempt = _reservations.startAttempt(tx, store, product, qty);
            if (!attempt.isPresent()) {
                return false;
            }
            Optional<Boolean> answer = _stores.reserve(store.getCode(), tx, product.getSku(), qty);
            if (!answer.isPresent()) {
                // The store may have reserved and lost the answer, so this attempt has to be undone
                _reservations.finishAttempt(attempt.get(), Reservation.Status.RELEASING);
            } else if (answer.get()) {
                _reservations.finishAttempt(attempt.get(), Reservation.Status.RESERVED);
                log.info("Transaction {}: {} of {} reserved at {}", tx, qty, product.getSku(), store.getCode());
                return true;
            } else {
                _reservations.finishAttempt(attempt.get(), Reservation.Status.REJECTED);
            }
        }
        return false;
    }

    /** Locations that answered and have enough stock, in the order in which they must be tried. */
    private List<Store> candidates(String sku, BigDecimal qty, List<StoreReply> replies) {
        Map<String, Store> byCode = new TreeMap<>();
        List<StockView> views = new ArrayList<>();
        for (StoreReply reply : replies) {
            Store store = _srepo.findByCode(reply.getStoreCode());
            if (store == null || !(store.isHeadquarters() || _properties.isStoreFallback())) {
                continue;
            }
            byCode.put(store.getCode(), store);
            reply.getStock().stream()
                    .filter(level -> level.getSku().equals(sku))
                    .map(level -> view(store, level, true))
                    .filter(v -> v.getAvailable().compareTo(qty) >= 0)
                    .forEach(views::add);
        }
        return views.stream().sorted(RESERVATION_ORDER).map(v -> byCode.get(v.getStoreCode())).collect(Collectors.toList());
    }

    private static List<StockView> merge(List<Inventory> known, List<StoreReply> replies) {
        return known.stream().map(i -> {
            Optional<StockLevel> live = replies.stream()
                    .filter(r -> r.getStoreCode().equals(i.getStore().getCode()))
                    .flatMap(r -> r.getStock().stream())
                    .filter(l -> l.getSku().equals(i.getProduct().getSku()))
                    .findFirst();
            StockLevel synced = new StockLevel(i.getProduct().getSku(), i.getProduct().getName(),
                    i.getQtyOnHand(), i.getSafetyStock(), 0, null);
            return view(i.getStore(), live.orElse(synced), live.isPresent());
        }).collect(Collectors.toList());
    }

    private static StockView view(Store store, StockLevel level, boolean live) {
        return new StockView(level.getSku(), level.getProductName(), store.getCode(), store.getName(), store.getLocationType(),
                level.getQtyOnHand(), level.getSafetyStock(),
                level.getQtyOnHand().subtract(level.getSafetyStock()).max(BigDecimal.ZERO),
                live, store.getLastSyncAt());
    }

    /** Adds up repeated products. Sorted, so that all orders reserve in the same order. */
    private static Map<String, BigDecimal> quantitiesBySku(List<ReserveStockRequest.Item> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("At least one item is required");
        }
        Map<String, BigDecimal> quantities = new TreeMap<>();
        for (ReserveStockRequest.Item item : items) {
            if (item.getSku() == null || item.getQuantity() == null || item.getQuantity().signum() <= 0) {
                throw new IllegalArgumentException("Each item needs a sku and a positive quantity");
            }
            quantities.merge(item.getSku(), item.getQuantity(), BigDecimal::add);
        }
        return quantities;
    }

    private Product requireProduct(String sku) {
        Product product = _prepo.findBySku(sku);
        if (product == null) {
            throw new NoSuchElementException("Unknown product " + sku);
        }
        return product;
    }
}
