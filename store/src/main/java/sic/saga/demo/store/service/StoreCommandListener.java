package sic.saga.demo.store.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import sic.saga.demo.store.config.StoreProperties;
import sic.saga.demo.store.messaging.StoreCommand;
import sic.saga.demo.store.messaging.StoreReply;

import java.util.Collections;

/** Answers the stock service. The store decides; the stock service only asks. */
@Component
public class StoreCommandListener {
    private final Logger __logger = LoggerFactory.getLogger(getClass());

    private final InventoryService inventory;
    private final StoreProperties properties;

    public StoreCommandListener(InventoryService inventory, StoreProperties properties) {
        this.inventory = inventory;
        this.properties = properties;
    }

    @RabbitListener(queues = "#{storeCommandsQueue.name}")
    public StoreReply onCommand(StoreCommand command) {
        switch (command.getType()) {
            case QUERY:
                return new StoreReply(properties.getCode(), true, inventory.levels(command.getSkus()));
            case RESERVE:
                boolean reserved = inventory.reserve(command.getTransactionId(), command.getSku(), command.getQuantity());
                __logger.info("Reservation of {} {} for transaction {}: {}", command.getQuantity(), command.getSku(),
                        command.getTransactionId(), reserved ? "accepted" : "refused");
                return new StoreReply(properties.getCode(), reserved, Collections.emptyList());
            case RELEASE:
                inventory.release(command.getTransactionId(), command.getSku());
                __logger.info("Transaction {} released {}", command.getTransactionId(), command.getSku());
                return new StoreReply(properties.getCode(), true, Collections.emptyList());
            default:
                throw new IllegalArgumentException("Unknown command " + command.getType());
        }
    }
}
