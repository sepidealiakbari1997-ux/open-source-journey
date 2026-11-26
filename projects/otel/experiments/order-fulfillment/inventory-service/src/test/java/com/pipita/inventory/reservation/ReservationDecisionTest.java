package com.pipita.inventory.reservation;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.pipita.inventory.outbox.ReservationOutbox;
import com.pipita.inventory.support.InventoryIntegrationTest;

class ReservationDecisionTest extends InventoryIntegrationTest {
    @Autowired private ReservationDecisionService decisionService;

    @Test
    void persistsOutboxClaimExpiry() {
        saveStock(10);
        var request = reserve(1);
        Instant expiry = Instant.parse("2030-01-01T12:00:00Z");
        ReservationOutbox outbox = outbox(request.orderId());
        outbox.setClaimedUntil(expiry);
        outboxRepository.saveAndFlush(outbox);
        assertEquals(expiry, outbox(request.orderId()).getClaimedUntil());
    }

    @Test
    void reservesStockAndCreatesDecisionAndOutbox() {
        saveStock(10);
        var request = request(10);

        var response = decisionService.makeDecision(request);

        assertResponse(response, request, ReservationStatus.RESERVED, null);
        assertStock(0);
        assertDecision(request, ReservationStatus.RESERVED, null);
        assertUnclaimedOutbox(request.orderId());
    }

    @Test
    void savesRejectedDecisionWhenStockIsInsufficient() {
        saveStock(10);
        var request = request(11);

        var response = decisionService.makeDecision(request);

        assertResponse(response, request, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
        assertStock(10);
        assertDecision(request, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
        assertNoOutbox(request.orderId());
    }

    @Test
    void savesRejectedDecisionWhenSkuIsUnknown() {
        var request = request(1); // No stock is created for this test's unique SKU.

        var response = decisionService.makeDecision(request);

        assertResponse(response, request, ReservationStatus.REJECTED, RejectionReason.UNKNOWN_SKU);
        assertDecision(request, ReservationStatus.REJECTED, RejectionReason.UNKNOWN_SKU);
        assertNoOutbox(request.orderId());
    }

    @Test
    void returnsExistingDecisionWithoutDeductingStockAgain() {
        saveStock(10);
        var request = request(5);

        var first = decisionService.makeDecision(request);
        var second = decisionService.makeDecision(request);

        assertResponse(first, request, ReservationStatus.RESERVED, null);
        assertEquals(first, second);
        assertStock(5);
        assertDecision(request, ReservationStatus.RESERVED, null);
        assertUnclaimedOutbox(request.orderId());
    }

    @Test
    void returnsOriginalRejectionAfterStockIsReplenished() {
        saveStock(10);
        var request = request(15);
        var first = decisionService.makeDecision(request);
        assertResponse(first, request, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
        assertStock(10);
        assertDecision(request, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
        assertNoOutbox(request.orderId());

        saveStock(20);
        var second = decisionService.makeDecision(request);

        assertEquals(first, second);
        assertStock(20);
        assertDecision(request, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
        assertNoOutbox(request.orderId());
    }

    @Test
    void doesNotRecreateOutboxWhenPublishedReservationIsRetried() {
        saveStock(10);
        var request = request(5);
        var first = decisionService.makeDecision(request);
        assertResponse(first, request, ReservationStatus.RESERVED, null);
        assertStock(5);
        assertDecision(request, ReservationStatus.RESERVED, null);
        assertUnclaimedOutbox(request.orderId());
        outboxRepository.deleteById(request.orderId());
        assertNoOutbox(request.orderId());

        var second = decisionService.makeDecision(request);

        assertEquals(first, second);
        assertStock(5);
        assertDecision(request, ReservationStatus.RESERVED, null);
        assertNoOutbox(request.orderId());
    }

    @Test
    void createsOnlyOneDecisionForConcurrentRequestsWithSameOrderId() {
        saveStock(10);
        var request = request(5);

        var outcomes = concurrently(10, () -> decisionService.makeDecision(request));

        for (var outcome : outcomes) {
            if (outcome.failure() == null) {
                assertResponse(outcome.value(), request, ReservationStatus.RESERVED, null);
            } else {
                assertTrue(isDuplicateDecision(outcome.failure()),
                        () -> "Unexpected failure: " + outcome.failure());
            }
        }
        assertDecision(request, ReservationStatus.RESERVED, null);
        assertStock(5);
        assertUnclaimedOutbox(request.orderId());
    }

    private boolean isDuplicateDecision(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())
                    && "reservation_decision_pkey".equals(violation.getConstraintName())) return true;
        }
        return false;
    }
}
