package sic.saga.demo.stock.service.ContactStore;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;
import sic.saga.demo.stock.config.MessagingConfig;
import sic.saga.demo.stock.config.StockProperties;
import sic.saga.demo.stock.messaging.StoreCommand;
import sic.saga.demo.stock.messaging.StoreReply;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Talks to the stores through their queues: sends a command and waits, for a
 * limited time, for the answers. A store that is offline simply doesn't answer.
 */
@Slf4j
@Service
public class ContactStoreService {

    private final RabbitTemplate rabbit;
    private final Queue storeRepliesQueue;
    private final StockProperties properties;
    private final Map<String, Pending> waiting = new ConcurrentHashMap<>();

    public ContactStoreService(RabbitTemplate rabbit, Queue storeRepliesQueue, StockProperties properties) {
        this.rabbit = rabbit;
        this.storeRepliesQueue = storeRepliesQueue;
        this.properties = properties;
    }

    /**
     * Asks every store for its stock. Returns when {@code expectedStores} have
     * answered or the time is over, with the answers received until then.
     */
    public List<StoreReply> queryAllStores(Collection<String> skus, int expectedStores) {
        return send(MessagingConfig.ALL_STORES, StoreCommand.query(skus), expectedStores, properties.getQueryTimeoutMs());
    }

    public Optional<StoreReply> queryStore(String storeCode, Collection<String> skus) {
        return first(send(storeCode, StoreCommand.query(skus), 1, properties.getQueryTimeoutMs()));
    }

    /**
     * Asks a store to reserve. An empty result means that the store didn't answer:
     * it may or may not have reserved, so the caller must release.
     */
    public Optional<Boolean> reserve(String storeCode, UUID transactionId, String sku, BigDecimal quantity) {
        return first(send(storeCode, StoreCommand.reserve(transactionId, sku, quantity), 1, properties.getCommandTimeoutMs()))
                .map(StoreReply::isAccepted);
    }

    /** Asks a store to undo a reservation. Returns true once the store confirms. */
    public boolean release(String storeCode, UUID transactionId, String sku) {
        return first(send(storeCode, StoreCommand.release(transactionId, sku), 1, properties.getCommandTimeoutMs()))
                .map(StoreReply::isAccepted)
                .orElse(false);
    }

    private List<StoreReply> send(String routingKey, StoreCommand command, int expected, long timeoutMs) {
        String correlationId = UUID.randomUUID().toString();
        Pending pending = new Pending(expected);
        waiting.put(correlationId, pending);
        try {
            rabbit.convertAndSend(MessagingConfig.COMMANDS_EXCHANGE, routingKey, command, message -> {
                message.getMessageProperties().setCorrelationId(correlationId);
                message.getMessageProperties().setReplyTo(storeRepliesQueue.getName());
                // Nobody is waiting after the timeout, so an offline store must not find old commands when it returns
                message.getMessageProperties().setExpiration(String.valueOf(timeoutMs));
                return message;
            });
            if (!pending.latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                log.warn("{} to {}: {} of {} stores answered in {} ms", command.getType(), routingKey,
                        pending.replies.size(), expected, timeoutMs);
            }
            return new ArrayList<>(pending.replies.values());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the stores", e);
        } finally {
            waiting.remove(correlationId);
        }
    }

    @RabbitListener(queues = "#{storeRepliesQueue.name}")
    public void onReply(StoreReply reply, @Header(AmqpHeaders.CORRELATION_ID) String correlationId) {
        Pending pending = waiting.get(correlationId);
        if (pending == null) {
            log.warn("Late answer from store {} ignored", reply.getStoreCode());
        } else if (pending.replies.putIfAbsent(reply.getStoreCode(), reply) == null) {
            pending.latch.countDown();
        }
    }

    private static Optional<StoreReply> first(List<StoreReply> replies) {
        return replies.stream().findFirst();
    }

    private static class Pending {
        private final Map<String, StoreReply> replies = new ConcurrentHashMap<>();
        private final CountDownLatch latch;

        private Pending(int expected) {
            this.latch = new CountDownLatch(expected);
        }
    }
}
