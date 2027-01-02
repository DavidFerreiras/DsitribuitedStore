package sic.saga.demo.store.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sic.saga.demo.store.config.MessagingConfig;
import sic.saga.demo.store.messaging.CustomerEvent;
import sic.saga.demo.store.messaging.StockEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Synchronises this store: its stock with the stock service and its customers with
 * the customer service. While the broker can't be reached they stay in the database, and are sent when it returns.
 */
@Component
public class StockSyncPublisher {
    private final Logger __logger = LoggerFactory.getLogger(getClass());

    private final InventoryService inventory;
    private final CustomerService customers;
    private final RabbitTemplate rabbit;
    private boolean online = true;
    private boolean snapshotPending = true;

    public StockSyncPublisher(InventoryService inventory, CustomerService customers, RabbitTemplate rabbit) {
        this.inventory = inventory;
        this.customers = customers;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${app.store.snapshot-interval-ms:60000}", initialDelayString = "${app.store.snapshot-interval-ms:60000}")
    public void scheduleSnapshot() {
        snapshotPending = true;
    }

    @Scheduled(fixedDelayString = "${app.store.sync-interval-ms:2000}", initialDelayString = "${app.store.sync-interval-ms:2000}")
    public void synchronise() {
        try {
            Map<Long, StockEvent> events = inventory.unpublishedEvents();
            for (Map.Entry<Long, StockEvent> e : events.entrySet()) {
                publish(MessagingConfig.EVENTS_QUEUE, e.getValue());
                inventory.markPublished(e.getKey());
            }
            for (Map.Entry<Long, CustomerEvent> e : customers.unpublished().entrySet()) {
                publish(MessagingConfig.CUSTOMERS_QUEUE, e.getValue());
                customers.markPublished(e.getKey());
            }
            if (snapshotPending) {
                publish(MessagingConfig.EVENTS_QUEUE, inventory.snapshot());
                snapshotPending = false;
            }
            if (!online) {
                __logger.info("Connection to the broker restored");
                online = true;
            }
        } catch (AmqpException e) {
            if (online) {
                __logger.warn("Working offline, the stock will be synchronised later: {}", e.getMessage());
                online = false;
                snapshotPending = true;
            }
        }
    }

    /** Returns only after the broker has the event stored in the queue. */
    private void publish(String queue, Object event) {
        CorrelationData confirmation = new CorrelationData(UUID.randomUUID().toString());
        rabbit.convertAndSend("", queue, event, confirmation);
        try {
            CorrelationData.Confirm confirm = confirmation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirm.isAck() || confirmation.getReturnedMessage() != null) {
                throw new AmqpException("The broker didn't accept the event: " + confirm.getReason());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Interrupted while waiting for the broker", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AmqpException("No confirmation from the broker", e);
        }
    }
}
