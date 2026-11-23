package com.pipita.inventory.reservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
public class ReservationTest {

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private ReservationService reservationService;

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
    public void returnsSameDecisionForConcurrentRequestsWithSameOrderId() {

        UUID orderId = UUID.randomUUID();
        ReservationRequest request = new ReservationRequest(orderId, 5L, sku);
        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Future<ReservationResponse>> futures = new ArrayList<>();
        var ready = new CountDownLatch(10);
        var start = new CountDownLatch(1);

        try {
            saveStock();

            for (int i = 0; i < 10; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS))
                        throw new IllegalStateException("Coordinator thread must be ready");
                    return reservationService.reserveOrRetrieve(request);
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

}
