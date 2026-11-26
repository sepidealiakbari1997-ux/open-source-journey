package com.pipita.inventory.support;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.pipita.inventory.outbox.ReservationOutbox;
import com.pipita.inventory.outbox.ReservationOutboxRepository;
import com.pipita.inventory.reservation.*;
import com.pipita.inventory.reservation.dto.ReservationRequest;
import com.pipita.inventory.reservation.dto.ReservationResponse;
import com.pipita.inventory.stock.Stock;
import com.pipita.inventory.stock.StockRepository;

/** Shared fixtures only: service transactions still commit normally in every test. */
@SpringBootTest
@ActiveProfiles("test")
public abstract class InventoryIntegrationTest {
    protected static final Instant EXPIRED_CLAIM = Instant.parse("2000-01-01T00:00:00Z");

    @Autowired protected StockRepository stockRepository;
    @Autowired protected ReservationDecisionRepository decisionRepository;
    @Autowired protected ReservationOutboxRepository outboxRepository;
    @Autowired protected ReservationService reservationService;

    protected String sku;
    private final Set<UUID> orders = new LinkedHashSet<>();
    private boolean cleanupSafe;

    @BeforeEach
    void prepareTestData() {
        sku = "TEST-" + UUID.randomUUID();
        orders.clear();
        cleanupSafe = true;
    }

    @AfterEach
    void removeTestData() {
        // Never delete rows that an unterminated worker could still access.
        if (!cleanupSafe) return;
        for (UUID orderId : orders) outboxRepository.deleteById(orderId);
        for (UUID orderId : orders) decisionRepository.deleteById(orderId);
        stockRepository.deleteById(sku);
    }

    protected void saveStock(long quantity) {
        Stock stock = new Stock();
        stock.setSku(sku);
        stock.setAvailableQuantity(quantity);
        stockRepository.save(stock);
    }

    protected ReservationRequest request(long quantity) {
        UUID orderId = UUID.randomUUID();
        orders.add(orderId);
        return new ReservationRequest(orderId, quantity, sku);
    }

    protected ReservationRequest reserve(long quantity) {
        ReservationRequest request = request(quantity);
        reservationService.reserveOrRetrieve(request);
        return request;
    }

    protected void assertStock(long expected) {
        assertEquals(expected, stockRepository.findById(sku).orElseThrow().getAvailableQuantity());
    }

    protected void assertDecision(ReservationRequest request, ReservationStatus status, RejectionReason reason) {
        ReservationDecision decision = decisionRepository.findById(request.orderId()).orElseThrow();
        assertAll(
                () -> assertEquals(request.orderId(), decision.getOrderId()),
                () -> assertEquals(request.sku(), decision.getSku()),
                () -> assertEquals(request.quantity(), decision.getQuantity()),
                () -> assertEquals(status, decision.getStatus()),
                () -> assertEquals(reason, decision.getRejectionReason()));
    }

    protected void assertResponse(ReservationResponse response, ReservationRequest request,
            ReservationStatus status, RejectionReason reason) {
        assertEquals(new ReservationResponse(request.orderId(), status.name(),
                reason == null ? null : reason.name()), response);
    }

    protected ReservationOutbox outbox(UUID orderId) {
        return outboxRepository.findById(orderId).orElseThrow();
    }

    protected void assertUnclaimedOutbox(UUID orderId) {
        assertNull(outbox(orderId).getClaimedUntil());
    }

    protected void assertNoOutbox(UUID orderId) {
        assertFalse(outboxRepository.existsById(orderId));
    }

    protected void expireClaim(UUID orderId) {
        ReservationOutbox outbox = outbox(orderId);
        outbox.setClaimedUntil(EXPIRED_CLAIM);
        outboxRepository.saveAndFlush(outbox);
    }

    protected <T> List<ConcurrentTestTasks.Outcome<T>> concurrently(int count, Callable<T> task) {
        return ConcurrentTestTasks.run(count, task, () -> cleanupSafe = false);
    }
}
