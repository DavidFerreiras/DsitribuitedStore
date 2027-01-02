package sic.saga.demo.store.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Queues used by the store. The names are a contract with the stock service,
 * which declares the same exchange and events queue. Everything is declared when
 * the broker is reached, so the store starts and sells without it.
 */
@Configuration
@EnableScheduling
public class MessagingConfig {

    public static final String COMMANDS_EXCHANGE = "store.commands";
    public static final String ALL_STORES = "ALL";
    public static final String EVENTS_QUEUE = "stock.events";
    public static final String EVENTS_DEAD_LETTER_QUEUE = "stock.events.dlq";

    /** Customers registered at the stores, for the customer service. */
    public static final String CUSTOMERS_QUEUE = "customer.events";
    public static final String CUSTOMERS_DEAD_LETTER_QUEUE = "customer.events.dlq";

    @Bean
    public Queue customerEventsQueue() {
        return QueueBuilder.durable(CUSTOMERS_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(CUSTOMERS_DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Queue customerEventsDeadLetterQueue() {
        return QueueBuilder.durable(CUSTOMERS_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public DirectExchange storeCommandsExchange() {
        return new DirectExchange(COMMANDS_EXCHANGE);
    }

    /** The subscription of this store. */
    @Bean
    public Queue storeCommandsQueue(StoreProperties properties) {
        return QueueBuilder.durable("store." + properties.getCode() + ".commands").build();
    }

    @Bean
    public Binding commandsForThisStore(Queue storeCommandsQueue, DirectExchange storeCommandsExchange, StoreProperties properties) {
        return BindingBuilder.bind(storeCommandsQueue).to(storeCommandsExchange).with(properties.getCode());
    }

    @Bean
    public Binding commandsForAllStores(Queue storeCommandsQueue, DirectExchange storeCommandsExchange) {
        return BindingBuilder.bind(storeCommandsQueue).to(storeCommandsExchange).with(ALL_STORES);
    }

    @Bean
    public Queue stockEventsQueue() {
        return QueueBuilder.durable(EVENTS_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(EVENTS_DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Queue stockEventsDeadLetterQueue() {
        return QueueBuilder.durable(EVENTS_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter(ObjectMapper mapper) {
        return new Jackson2JsonMessageConverter(mapper);
    }
}
