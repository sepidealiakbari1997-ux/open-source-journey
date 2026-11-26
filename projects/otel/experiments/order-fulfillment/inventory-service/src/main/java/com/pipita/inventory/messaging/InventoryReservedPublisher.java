package com.pipita.inventory.messaging;

import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.pipita.inventory.event.InventoryReserved;
import com.pipita.inventory.messaging.exception.PublicationRejectedException;
import com.pipita.inventory.messaging.exception.UnroutableMessageException;

import tools.jackson.databind.ObjectMapper;

@Service
public class InventoryReservedPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper mapper;
    private final String exchangeName;
    private final String bindingKey;

    public InventoryReservedPublisher(RabbitTemplate rabbitTemplate, ObjectMapper mapper,
            @Value("${queue.exchange.name}") String exchangeName, @Value("${queue.binding.key}") String bindingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.mapper = mapper;
        this.exchangeName = exchangeName;
        this.bindingKey = bindingKey;
    }

    public void publish(InventoryReserved inventoryReserved)
            throws InterruptedException, ExecutionException, TimeoutException {

        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setContentEncoding("UTF-8");
        properties.setMessageId(inventoryReserved.orderId().toString());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        String json = mapper.writeValueAsString(inventoryReserved);
        Message message = new Message(
                json.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                properties);
        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.send(exchangeName, bindingKey, message, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
        if (!confirm.ack())
            throw new PublicationRejectedException("RabbitMQ rejected publication");
        if (correlation.getReturned() != null)
            throw new UnroutableMessageException("Message could not be routed to the queue");
    }
}
