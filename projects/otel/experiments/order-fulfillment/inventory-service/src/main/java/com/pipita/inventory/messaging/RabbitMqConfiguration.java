package com.pipita.inventory.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfiguration {

    @Value("${queue.exchange.name}")
    private String exchangeName;

    @Value("${queue.queue.name}")
    private String queueName;

    @Value("${queue.binding.key}")
    private String bindingKey;

    @Bean
    public DirectExchange inventoryExchange() {
        return new DirectExchange(exchangeName, true, false);
    }

    @Bean
    public Queue fulfilmentReservationQueue() {
        return new Queue(queueName, true, false, false);
    }

    @Bean
    public Binding inventoryReservedBinding(Queue fulfilmentReservationQueue,
            DirectExchange inventoryExchange) {
        return BindingBuilder.bind(fulfilmentReservationQueue)
                .to(inventoryExchange)
                .with(bindingKey);
    }
}
