package sic.saga.demo.stock.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sic.saga.demo.stock.config.MessagingConfig;
import sic.saga.demo.stock.entity.Product;
import sic.saga.demo.stock.entity.Store;
import sic.saga.demo.stock.messaging.StockEvent;
import sic.saga.demo.stock.messaging.StockLevel;
import sic.saga.demo.stock.repository.InventoryRepository;
import sic.saga.demo.stock.repository.ProductRepository;
import sic.saga.demo.stock.repository.StockMovementRepository;
import sic.saga.demo.stock.repository.StoreRepository;

import java.time.Instant;

/**
 * Keeps the overview of the stock at every location, including headquarters,
 * from the events that they publish. This is the only code that writes the
 * inventory of this service. If the database is down the event goes back to the
 * queue; an event that can never be stored goes to the dead letter queue.
 */
@Slf4j
@Service
public class StockSyncService {

    private final StoreRepository stores;
    private final ProductRepository products;
    private final InventoryRepository inventory;
    private final StockMovementRepository movements;

    public StockSyncService(StoreRepository stores, ProductRepository products, InventoryRepository inventory,
                            StockMovementRepository movements) {
        this.stores = stores;
        this.products = products;
        this.inventory = inventory;
        this.movements = movements;
    }

    @RabbitListener(queues = MessagingConfig.EVENTS_QUEUE)
    @Transactional
    public void onStockEvent(StockEvent event) {
        try {
            Store store = registerStore(event);
            for (StockLevel level : event.getStock()) {
                inventory.applyIfNewer(store.getId(), product(level.getSku(), level.getProductName()).getId(),
                        level.getQtyOnHand(), level.getSafetyStock(), level.getVersion(),
                        level.getPrice() == null ? null : level.getPrice().toPlainString());
            }
            StockEvent.Movement m = event.getMovement();
            if (m != null) {
                movements.insertIfAbsent(store.getId(), product(m.getSku(), m.getSku()).getId(), m.getQtyDelta(), m.getReason(),
                        m.getTransactionId() == null ? null : m.getTransactionId().toString(),
                        m.getEventId(), m.getCreatedAt());
            }
            log.debug("Synchronised {} products of store {}", event.getStock().size(), event.getStoreCode());
        } catch (DataIntegrityViolationException e) {
            throw new AmqpRejectAndDontRequeueException("Invalid stock event from " + event.getStoreCode(), e);
        }
    }

    /** A new location needs no configuration here: its first event registers it. */
    private Store registerStore(StockEvent event) {
        Store store = stores.findByCode(event.getStoreCode());
        if (store == null) {
            log.info("New location registered: {} ({})", event.getStoreCode(), event.getLocationType());
            store = new Store();
            store.setCode(event.getStoreCode());
        }
        store.setName(event.getStoreName());
        store.setLocationType(event.getLocationType());
        store.setLastSyncAt(Instant.now());
        return stores.saveAndFlush(store);
    }

    private Product product(String sku, String name) {
        Product product = products.findBySku(sku);
        return product != null ? product : products.saveAndFlush(new Product(sku, name, null, true));
    }
}
