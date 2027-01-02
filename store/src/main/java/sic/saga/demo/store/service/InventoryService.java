package sic.saga.demo.store.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sic.saga.demo.store.config.StoreProperties;
import sic.saga.demo.store.entity.Inventory;
import sic.saga.demo.store.entity.Price;
import sic.saga.demo.store.entity.Product;
import sic.saga.demo.store.entity.Reservation;
import sic.saga.demo.store.entity.StockMovement;
import sic.saga.demo.store.entity.Store;
import sic.saga.demo.store.exception.StoreException;
import sic.saga.demo.store.messaging.StockEvent;
import sic.saga.demo.store.messaging.StockLevel;
import sic.saga.demo.store.model.InventoryMovement;
import sic.saga.demo.store.model.SaleRequest;
import sic.saga.demo.store.repository.InventoryRepository;
import sic.saga.demo.store.repository.ProductRepository;
import sic.saga.demo.store.repository.ReservationRepository;
import sic.saga.demo.store.repository.StockMovementRepository;
import sic.saga.demo.store.repository.StoreRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The stock of this location. All changes go through {@link #move}, which also
 * records the movement to be sent to the stock service.
 */
@Service
@Transactional
public class InventoryService {

    private final StoreProperties properties;
    private final StoreRepository stores;
    private final ProductRepository products;
    private final InventoryRepository inventory;
    private final StockMovementRepository movements;
    private final ReservationRepository reservations;
    private final SaleLedger sales;
    private final StoreService prices;

    public InventoryService(StoreProperties properties, StoreRepository stores, ProductRepository products,
                            InventoryRepository inventory, StockMovementRepository movements,
                            ReservationRepository reservations, SaleLedger sales, StoreService prices) {
        this.properties = properties;
        this.stores = stores;
        this.products = products;
        this.inventory = inventory;
        this.movements = movements;
        this.reservations = reservations;
        this.sales = sales;
        this.prices = prices;
    }

    /** A sale at the counter. May use all the stock, including the safety stock. */
    public void sell(SaleRequest sale) {
        if (properties.getLocationType() == StoreProperties.LocationType.HQ) {
            throw new StoreException("Headquarters doesn't make local sales");
        }
        if (sale.getSaleId() == null || sale.getItems() == null || sale.getItems().isEmpty()) {
            throw new StoreException("A sale needs a saleId and at least one item");
        }
        // Sorted, so that two sales always lock the products in the same order
        Map<String, BigDecimal> quantities = new TreeMap<>();
        for (SaleRequest.Item item : sale.getItems()) {
            if (item.getSku() == null || item.getQuantity() == null || item.getQuantity().signum() <= 0) {
                throw new StoreException("Each item needs a sku and a positive quantity");
            }
            quantities.merge(item.getSku(), item.getQuantity(), BigDecimal::add);
        }
        Store store = ownStore();
        sales.lock(store);
        if (movements.existsByTransactionIdAndReason(sale.getSaleId(), StockMovement.Reason.SALE)) {
            return;
        }
        Map<Product, BigDecimal> lines = new LinkedHashMap<>();
        quantities.forEach((sku, quantity) -> lines.put(requireProduct(sku), quantity));
        Long id = sales.record(store, sale, lines);
        lines.forEach((product, quantity) -> take(product, quantity, StockMovement.Reason.SALE, sale.getSaleId(), id));
    }

    /** Stock leaving (positive) or entering (negative) this store for other reasons. */
    public void adjust(List<InventoryMovement> lm) {
        Map<String, BigDecimal> quantities = new TreeMap<>();
        for (InventoryMovement m : lm) {
            if (!properties.getCode().equals(m.getStoreCode())) {
                throw new StoreException("This is store " + properties.getCode() + ": the stock of " + m.getStoreCode() + " can't be changed here");
            }
            quantities.merge(m.getSku(), m.getQuantity(), BigDecimal::add);
        }
        quantities.forEach((sku, quantity) -> take(requireProduct(sku), quantity, StockMovement.Reason.ADJUSTMENT, null, null));
    }

    /**
     * Reserves stock for an online order, never going below the safety stock.
     * The stock leaves the inventory now and returns only if it is released.
     */
    public boolean reserve(UUID transactionId, String sku, BigDecimal quantity) {
        Product product = products.findBySku(sku);
        if (product == null) {
            return false;
        }
        Optional<Inventory> stock = inventory.lock(ownStore(), product);
        Optional<Reservation> previous = reservations.findByTransactionIdAndProduct(transactionId, product);
        if (previous.isPresent()) {
            return previous.get().getStatus() == Reservation.Status.RESERVED;
        }
        boolean enough = stock.isPresent()
                && stock.get().getQtyOnHand().subtract(stock.get().getSafetyStock()).compareTo(quantity) >= 0;
        if (enough) {
            move(stock.get(), quantity.negate(), StockMovement.Reason.ONLINE_RESERVATION, transactionId, null);
        }
        reservations.save(new Reservation(transactionId, product, quantity,
                enough ? Reservation.Status.RESERVED : Reservation.Status.REJECTED));
        return enough;
    }

    /**
     * Returns the stock of a reservation. Repeatable. A release that arrives before
     * its reservation is remembered, and the reservation is then refused.
     */
    public void release(UUID transactionId, String sku) {
        Product product = products.findBySku(sku);
        if (product == null) {
            return;
        }
        Optional<Inventory> stock = inventory.lock(ownStore(), product);
        Optional<Reservation> previous = reservations.findByTransactionIdAndProduct(transactionId, product);
        if (!previous.isPresent()) {
            reservations.save(new Reservation(transactionId, product, BigDecimal.ZERO, Reservation.Status.RELEASED));
        } else if (previous.get().getStatus() == Reservation.Status.RESERVED) {
            move(stock.get(), previous.get().getQty(), StockMovement.Reason.RESERVATION_RELEASE, transactionId, null);
            previous.get().setStatus(Reservation.Status.RELEASED);
        }
    }

    /** Current stock of the given products, or of all of them when the list is empty. */
    @Transactional(readOnly = true)
    public List<StockLevel> levels(List<String> skus) {
        return inventory.findByStore(ownStore()).stream()
                .filter(i -> skus == null || skus.isEmpty() || skus.contains(i.getProduct().getSku()))
                .map(InventoryService::level)
                .collect(Collectors.toList());
    }

    /** Everything this store has, with prices, sent periodically to correct any difference in the stock service. */
    @Transactional(readOnly = true)
    public StockEvent snapshot() {
        Store store = ownStore();
        List<StockLevel> levels = inventory.findByStore(store).stream().map(i -> {
            StockLevel level = level(i);
            level.setPrice(prices.findPrice(store, i.getProduct()).map(Price::getAmount).orElse(null));
            return level;
        }).collect(Collectors.toList());
        return event(levels, null);
    }

    /** The oldest movements not yet sent, by id. Each carries the current stock of its product. */
    @Transactional(readOnly = true)
    public Map<Long, StockEvent> unpublishedEvents() {
        Map<Long, StockEvent> events = new LinkedHashMap<>();
        for (StockMovement m : movements.findTop100ByPublishedAtIsNullOrderById()) {
            StockLevel level = level(inventory.findByStoreAndProduct(m.getStore(), m.getProduct()));
            events.put(m.getId(), event(Collections.singletonList(level), new StockEvent.Movement(
                    m.getEventId(), m.getTransactionId(), m.getProduct().getSku(), m.getQtyDelta(),
                    m.getReason().name(), m.getCreatedAt())));
        }
        return events;
    }

    public void markPublished(Long movementId) {
        movements.findById(movementId).ifPresent(m -> m.setPublishedAt(Instant.now()));
    }

    private void take(Product product, BigDecimal quantity, StockMovement.Reason reason, UUID transactionId, Long saleId) {
        Inventory stock = inventory.lock(ownStore(), product)
                .filter(i -> i.getQtyOnHand().compareTo(quantity) >= 0)
                .orElseThrow(() -> new StoreException("Not sufficient stock for product " + product.getSku()));
        move(stock, quantity.negate(), reason, transactionId, saleId);
    }

    private Product requireProduct(String sku) {
        return Optional.ofNullable(products.findBySku(sku)).orElseThrow(() -> new StoreException("Unknown product " + sku));
    }

    /** The movement is saved in the same transaction as the stock: both happen or neither does. */
    private void move(Inventory stock, BigDecimal delta, StockMovement.Reason reason, UUID transactionId, Long saleId) {
        stock.move(delta);
        movements.save(new StockMovement(stock, delta, reason, transactionId, saleId));
    }

    private StockEvent event(List<StockLevel> levels, StockEvent.Movement movement) {
        Store store = ownStore();
        return new StockEvent(store.getCode(), store.getName(), properties.getLocationType().name(), levels, movement);
    }

    private static StockLevel level(Inventory i) {
        return new StockLevel(i.getProduct().getSku(), i.getProduct().getName(), i.getQtyOnHand(), i.getSafetyStock(), i.getVersion(), null);
    }

    private Store ownStore() {
        Store store = stores.findByCode(properties.getCode());
        if (store == null) {
            throw new IllegalStateException("Store " + properties.getCode() + " isn't in this database. Check STORE_CODE");
        }
        return store;
    }
}
