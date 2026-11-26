package com.pipita.inventory.support;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.pipita.inventory.event.InventoryReserved;

import tools.jackson.databind.ObjectMapper;

/** Subclasses supply distinct test exchange/queue names using TestPropertySource. */
public abstract class RabbitIntegrationTest extends InventoryIntegrationTest {
    @Autowired protected RabbitAdmin admin;
    @Autowired protected RabbitTemplate template;
    @Autowired protected Binding inventoryReservedBinding;
    @Autowired protected ObjectMapper mapper;
    @Value("${queue.queue.name}") protected String queueName;
    @Value("${queue.exchange.name}") protected String exchangeName;

    @BeforeEach
    void declareBrokerResources() {
        // Clear only this class's dedicated test queue, including leftovers from an aborted run.
        admin.deleteQueue(queueName);
        admin.initialize();
    }

    @AfterEach
    void removeBrokerResources() {
        try {
            admin.deleteQueue(queueName);
        } finally {
            admin.deleteExchange(exchangeName);
        }
    }

    protected InventoryReserved receiveEvent() {
        Message received = template.receive(queueName, 5_000);
        assertNotNull(received, "Expected an event in " + queueName);
        return mapper.readValue(received.getBody(), InventoryReserved.class);
    }
}
