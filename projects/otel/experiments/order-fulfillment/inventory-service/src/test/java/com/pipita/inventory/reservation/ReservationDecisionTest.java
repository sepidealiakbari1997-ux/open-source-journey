package com.pipita.inventory.reservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.pipita.inventory.reservation.constant.RejectionReason;
import com.pipita.inventory.reservation.constant.ReservationStatus;
import com.pipita.inventory.reservation.dto.ReservationRequest;
import com.pipita.inventory.reservation.dto.ReservationResponse;
import com.pipita.inventory.stock.Stock;
import com.pipita.inventory.stock.StockRepository;

@SpringBootTest
@ActiveProfiles("test")
public class ReservationDecisionTest {

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private ReservationDecisionService decisionService;

    @Autowired
    private ReservationDecisionRepository decisionRepository;

    @Autowired
    private ReservationOutboxRepository outboxRepository;

    private final String sku = "BOOK-TEST";
    private final long availableQuantity = 10L;

    private void saveStock() {
        Stock initialStock = new Stock();
        initialStock.setSku(sku);
        initialStock.setAvailableQuantity(availableQuantity);
        stockRepository.save(initialStock);
    }

    private void assertStock(String sku, long expectedQuantity) {
        Stock finalStock = stockRepository.findById(sku).orElseThrow();
        assertEquals(expectedQuantity, finalStock.getAvailableQuantity());
    }

    private void assertDecision(UUID orderId, long expectedQuantity, ReservationStatus expectedStatus,
            RejectionReason expectedRejectionReason) {
        ReservationDecision decision = decisionRepository.findById(orderId).orElseThrow();
        assertEquals(sku, decision.getSku());
        assertEquals(expectedQuantity, decision.getQuantity());
        assertEquals(expectedStatus, decision.getStatus());
        if (expectedStatus == ReservationStatus.RESERVED)
            assertNull(decision.getRejectionReason());
        else
            assertEquals(expectedRejectionReason, decision.getRejectionReason());

    }

    private void assertOutboxExistence(UUID orderId) {
        boolean outboxExists = outboxRepository.existsById(orderId);
        assertTrue(outboxExists);
    }

    private void assertOutboxNotExistence(UUID orderId) {
        boolean outboxExists = outboxRepository.existsById(orderId);
        assertFalse(outboxExists);
    }

    private void assertReservationResponse(ReservationResponse response, UUID expectedOrderId,
            ReservationStatus expectedStatus, RejectionReason expectedRejectionReason) {
        assertEquals(expectedOrderId, response.orderId());
        assertEquals(expectedStatus.name(), response.status());
        if (expectedStatus == ReservationStatus.RESERVED)
            assertNull(response.rejectionReason());
        else
            assertEquals(expectedRejectionReason.name(), response.rejectionReason());
    }

    @Test
    public void reservesStockAndCreatesDecisionAndOutbox() {

        UUID orderId = UUID.randomUUID();

        try {
            saveStock();
            ReservationRequest request = new ReservationRequest(orderId, 10L, sku);
            ReservationResponse response = decisionService.makeDecision(request);
            assertReservationResponse(response, orderId, ReservationStatus.RESERVED, null);
            assertStock(sku, availableQuantity - 10L);
            assertDecision(orderId, 10L, ReservationStatus.RESERVED, null);
            assertOutboxExistence(orderId);

        } finally {
            stockRepository.deleteById(sku);
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
        }

    }

    @Test
    public void savesRejectedDecisionWhenStockIsInsufficient() {
        UUID orderId = UUID.randomUUID();
        saveStock();
        ReservationRequest request = new ReservationRequest(orderId, 11L, sku);
        try {
            ReservationResponse response = decisionService.makeDecision(request);
            assertReservationResponse(response, orderId, ReservationStatus.REJECTED,
                    RejectionReason.INSUFFICIENT_STOCK);
            assertStock(sku, availableQuantity);
            assertDecision(orderId, 11L, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
            assertOutboxNotExistence(orderId);

        } finally {
            stockRepository.deleteById(sku);
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
        }

    }

    @Test
    public void savesRejectedDecisionWhenSkuIsUnknown() {
        UUID orderId = UUID.randomUUID();
        ReservationRequest request = new ReservationRequest(orderId, 1L, sku);
        try {
            ReservationResponse response = decisionService.makeDecision(request);
            assertReservationResponse(response, orderId, ReservationStatus.REJECTED, RejectionReason.UNKNOWN_SKU);
            assertDecision(orderId, 1L, ReservationStatus.REJECTED, RejectionReason.UNKNOWN_SKU);
            assertOutboxNotExistence(orderId);

        } finally {
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
        }

    }

    @Test
    public void returnsExistingDecisionWithoutDeductingStockAgain() {

        UUID orderId = UUID.randomUUID();

        try {
            saveStock();
            ReservationRequest request = new ReservationRequest(orderId, 5L, sku);
            // call make decision for the same order multiple time
            ReservationResponse res1 = decisionService.makeDecision(request);
            ReservationResponse res2 = decisionService.makeDecision(request);

            assertReservationResponse(res1, orderId, ReservationStatus.RESERVED, null);
            assertReservationResponse(res2, orderId, ReservationStatus.RESERVED, null);
            assertStock(sku, 5);
            assertEquals(res1, res2);
            assertDecision(orderId, 5L, ReservationStatus.RESERVED, null);
            assertOutboxExistence(orderId);

        } finally {
            stockRepository.deleteById(sku);
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
        }
    }

    @Test
    public void returnsOriginalRejectionAfterStockIsReplenished() {
        UUID orderId = UUID.randomUUID();

        try {
            // first try
            saveStock();
            ReservationRequest request = new ReservationRequest(orderId, 15L, sku);
            ReservationResponse res = decisionService.makeDecision(request);
            assertReservationResponse(res, orderId, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
            assertStock(sku, 10);
            assertDecision(orderId, 15L, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
            assertOutboxNotExistence(orderId);

            // replenish stock
            Stock stock = new Stock();
            stock.setSku(sku);
            stock.setAvailableQuantity(20L);
            stockRepository.save(stock);

            // second try
            res = decisionService.makeDecision(request);
            assertReservationResponse(res, orderId, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
            assertStock(sku, 20L);
            assertDecision(orderId, 15L, ReservationStatus.REJECTED, RejectionReason.INSUFFICIENT_STOCK);
            assertOutboxNotExistence(orderId);

        } finally {
            stockRepository.deleteById(sku);
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
        }
    }

    @Test
    public void doesNotRecreateOutboxWhenPublishedReservationIsRetried() {
        UUID orderId = UUID.randomUUID();
        try {
            saveStock();

            ReservationRequest request = new ReservationRequest(orderId, 5L, sku);
            ReservationResponse initialResponse = decisionService.makeDecision(request);
            assertReservationResponse(initialResponse, orderId, ReservationStatus.RESERVED, null);
            assertStock(sku, 5L);
            assertDecision(orderId, 5L, ReservationStatus.RESERVED, null);
            assertOutboxExistence(orderId);

            outboxRepository.deleteById(orderId);
            assertOutboxNotExistence(orderId);

            ReservationResponse finalResponse = decisionService.makeDecision(request);
            assertReservationResponse(finalResponse, orderId, ReservationStatus.RESERVED, null);
            assertStock(sku, 5L);
            assertDecision(orderId, 5L, ReservationStatus.RESERVED, null);
            assertOutboxNotExistence(orderId);

        } finally {
            stockRepository.deleteById(sku);
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
        }
    }

    @Test
    public void createsOnlyOneDecisionForConcurrentRequestsWithSameOrderId() {
        UUID orderId = UUID.randomUUID();
        int tn = 10;
        var ready = new CountDownLatch(10);
        var start = new CountDownLatch(1);
        ReservationRequest request = new ReservationRequest(orderId, 5L, sku);
        ExecutorService pool = Executors.newFixedThreadPool(tn);
        List<Future<ReservationResponse>> futures = new ArrayList<>();
        try {

            // save stock
            saveStock();

            for (int i = 0; i < tn; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS))
                        throw new IllegalStateException("Coordinator thread must be ready");
                    return decisionService.makeDecision(request);
                }));
            }

            try {
                if (!ready.await(10, TimeUnit.SECONDS))
                    throw new AssertionError("All workers must be ready");

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Interrupted while waiting", e);
            }

            // worker threads would continue
            start.countDown();

            for (Future<ReservationResponse> fr : futures) {
                try {
                    ReservationResponse r = fr.get(10, TimeUnit.SECONDS);
                    assertReservationResponse(r, orderId, ReservationStatus.RESERVED, null);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("Interrupted while waiting for a result", e);
                } catch (TimeoutException e) {
                    throw new AssertionError("Timeout while waiting for a result", e);
                } catch (ExecutionException e) {
                    if (!isDuplicateDecision(e))
                        throw new AssertionError("Unexpected exception during reservation execution", e);
                }
            }

            assertDecision(orderId, 5L, ReservationStatus.RESERVED, null);
            assertStock(sku, 5L);
            assertOutboxExistence(orderId);

        } finally {
            pool.shutdownNow();
            try {
                if (!pool.awaitTermination(10, TimeUnit.SECONDS)) {
                    throw new AssertionError("Workers did not stop; test records retained to avoid concurrent cleanup");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError("Interrupted waiting for workers; test records retained", e);
            }
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
            stockRepository.deleteById(sku);
        }
    }

    private boolean isDuplicateDecision(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())
                    && "reservation_decision_pkey".equals(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }

}
