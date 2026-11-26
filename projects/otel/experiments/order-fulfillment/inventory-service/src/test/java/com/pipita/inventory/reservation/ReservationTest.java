package com.pipita.inventory.reservation;

import org.junit.jupiter.api.Test;

import com.pipita.inventory.support.InventoryIntegrationTest;

class ReservationTest extends InventoryIntegrationTest {
    @Test
    void returnsSameDecisionForConcurrentRequestsWithSameOrderId() {
        saveStock(10);
        var request = request(5);

        var outcomes = concurrently(10, () -> reservationService.reserveOrRetrieve(request));

        for (var outcome : outcomes) {
            assertResponse(outcome.requireSuccess(), request, ReservationStatus.RESERVED, null);
        }
        assertDecision(request, ReservationStatus.RESERVED, null);
        assertStock(5);
        assertUnclaimedOutbox(request.orderId());
    }
}
