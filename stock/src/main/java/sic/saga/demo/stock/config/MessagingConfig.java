package sic.saga.demo.stock.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.AnonymousQueue;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Queues used by the stock service. The names are a contract with the store
 * service, which declares the same exchange and queues.
 */
@Configuration
@EnableScheduling
public class MessagingConfig {

    /** Commands to the stores. Routing key: the store code, or {@link #ALL_STORES}. */
    public static final String COMMANDS_EXCHANGE = "store.commands";
    public static final String ALL_STORES = "ALL";
    /** Stock changes published by the stores. */
    public static final String EVENTS_QUEUE = "stock.events";
    public static final String EVENTS_DEAD_LETTER_QUEUE = "stock.events.dlq";

    @Bean
    public DirectExchange storeCommandsExchange() {
        return new DirectExchange(COMMANDS_EXCHANGE);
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

    /** Where the stores send their answers. Each instance of this service has its own. */
    @Bean
    public Queue storeRepliesQueue() {
        return new AnonymousQueue();
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter(ObjectMapper mapper) {
        return new Jackson2JsonMessageConverter(mapper);
    }
}
