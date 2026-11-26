package com.pipita.inventory.outbox;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import com.pipita.inventory.event.InventoryReserved;
import com.pipita.inventory.support.RabbitIntegrationTest;

@TestPropertySource(properties = {
        "queue.exchange.name=inventory.manager.test",
        "queue.queue.name=fulfillment.manager.test"
})
class ReservationOutboxManagerTest extends RabbitIntegrationTest {
    @Autowired private ReservationOutboxManager manager;

    @Test
    void publishesEventAndDeletesOutboxEntryAfterSuccess() throws InterruptedException {
        saveStock(10);
        var request = reserve(2);
        assertEquals(request.orderId(), outbox(request.orderId()).getOrderId());

        manager.handleOutboxes();

        assertNoOutbox(request.orderId());
        assertEquals(new InventoryReserved(request.orderId(), sku, 2L), receiveEvent());
        assertTrue(decisionRepository.existsById(request.orderId()));
    }

    @Test
    void retainsOutboxEntryWhenPublicationIsUnroutable() throws InterruptedException {
        saveStock(10);
        var request = reserve(2);
        assertEquals(request.orderId(), outbox(request.orderId()).getOrderId());
        admin.removeBinding(inventoryReservedBinding);

        manager.handleOutboxes();

        assertNotNull(outbox(request.orderId()).getClaimedUntil());
        assertNull(template.receive(queueName, 5_000));
        assertTrue(decisionRepository.existsById(request.orderId()));
    }

    @Test
    void publishesRetainedEntryAfterRoutingIsRestoredAndClaimExpires() throws InterruptedException {
        saveStock(10);
        var request = reserve(2);
        assertEquals(request.orderId(), outbox(request.orderId()).getOrderId());
        admin.removeBinding(inventoryReservedBinding);
        manager.handleOutboxes();
        assertNotNull(outbox(request.orderId()).getClaimedUntil());

        expireClaim(request.orderId());
        admin.declareBinding(inventoryReservedBinding);
        manager.handleOutboxes();

        assertNoOutbox(request.orderId());
        assertEquals(new InventoryReserved(request.orderId(), sku, 2L), receiveEvent());
        assertTrue(decisionRepository.existsById(request.orderId()));
    }
}
