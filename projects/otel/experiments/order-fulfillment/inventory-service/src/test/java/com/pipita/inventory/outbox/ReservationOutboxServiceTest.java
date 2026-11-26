package com.pipita.inventory.outbox;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.pipita.inventory.event.InventoryReserved;
import com.pipita.inventory.support.InventoryIntegrationTest;

class ReservationOutboxServiceTest extends InventoryIntegrationTest {
    private static final Duration CLAIM_DURATION = Duration.ofMinutes(1);
    @Autowired private ReservationOutboxService service;

    @Test
    void claimsAvailableEntryAndExcludesItUntilExpiry() {
        saveStock(10);
        var request = reserve(2);

        var events = service.claimAvailableOutboxes(1, CLAIM_DURATION);

        assertEquals(java.util.List.of(new InventoryReserved(request.orderId(), sku, 2L)), events);
        assertNotNull(outbox(request.orderId()).getClaimedUntil());
        assertTrue(service.claimAvailableOutboxes(1, CLAIM_DURATION).isEmpty());
    }

    @Test
    void reclaimsEntryAfterClaimExpires() {
        saveStock(10);
        var request = reserve(2);
        assertEquals(1, service.claimAvailableOutboxes(1, CLAIM_DURATION).size());
        expireClaim(request.orderId());

        var events = service.claimAvailableOutboxes(1, CLAIM_DURATION);

        assertEquals(java.util.List.of(new InventoryReserved(request.orderId(), sku, 2L)), events);
        var renewedExpiry = outbox(request.orderId()).getClaimedUntil();
        assertNotNull(renewedExpiry);
        assertTrue(renewedExpiry.isAfter(EXPIRED_CLAIM));
    }

    @Test
    void concurrentWorkersClaimDifferentOutboxEntries() {
        saveStock(10);
        var first = reserve(2);
        var second = reserve(2);
        assertUnclaimedOutbox(first.orderId());
        assertUnclaimedOutbox(second.orderId());

        var outcomes = concurrently(2, () -> service.claimAvailableOutboxes(1, CLAIM_DURATION));
        var firstBatch = outcomes.get(0).requireSuccess();
        var secondBatch = outcomes.get(1).requireSuccess();

        assertEquals(1, firstBatch.size());
        assertEquals(1, secondBatch.size());
        var firstEvent = firstBatch.get(0);
        var secondEvent = secondBatch.get(0);
        assertNotEquals(firstEvent.orderId(), secondEvent.orderId());
        assertEquals(Set.of(first.orderId(), second.orderId()),
                Set.of(firstEvent.orderId(), secondEvent.orderId()));
        assertEquals(sku, firstEvent.sku());
        assertEquals(sku, secondEvent.sku());
        assertEquals(2L, firstEvent.quantity());
        assertEquals(2L, secondEvent.quantity());
        assertNotNull(outbox(first.orderId()).getClaimedUntil());
        assertNotNull(outbox(second.orderId()).getClaimedUntil());
    }
}
