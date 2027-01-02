package sic.saga.demo.customer.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The names are a contract with the store service, which declares the same queues. */
@Configuration
public class MessagingConfig {

    /** Customers registered at the stores. */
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
    public Jackson2JsonMessageConverter messageConverter(ObjectMapper mapper) {
        return new Jackson2JsonMessageConverter(mapper);
    }
}
