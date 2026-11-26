package com.pipita.inventory.messaging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import com.pipita.inventory.event.InventoryReserved;
import com.pipita.inventory.messaging.exception.UnroutableMessageException;
import com.pipita.inventory.support.RabbitIntegrationTest;

@TestPropertySource(properties = {
        "queue.exchange.name=inventory.publisher.test",
        "queue.queue.name=fulfillment.publisher.test"
})
class InventoryReservedPublisherTest extends RabbitIntegrationTest {
    @Autowired private InventoryReservedPublisher publisher;

    @Test
    void publishesInventoryReservedEventToFulfillmentQueue() throws Exception {
        var event = new InventoryReserved(UUID.randomUUID(), sku, 10L);

        publisher.publish(event);

        assertEquals(event, receiveEvent());
    }

    @Test
    void failsWhenInventoryReservedEventHasNoMatchingBinding() {
        var event = new InventoryReserved(UUID.randomUUID(), sku, 10L);
        admin.removeBinding(inventoryReservedBinding);

        assertThrows(UnroutableMessageException.class, () -> publisher.publish(event));
    }
}
