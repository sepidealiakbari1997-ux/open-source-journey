package com.pipita.inventory.reservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;
import org.mockito.AdditionalAnswers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.test.context.ActiveProfiles;

import com.pipita.inventory.reservation.dto.ReservationRequest;
import com.pipita.inventory.reservation.mapper.DecisionMapper;
import com.pipita.inventory.stock.Stock;
import com.pipita.inventory.stock.StockRepository;
import com.pipita.inventory.stock.StockService;

@SpringBootTest
@ActiveProfiles("test")
@Import(ReservationRollbackTest.FailureConfiguration.class)
class ReservationRollbackTest {

    private static final RuntimeException OUTBOX_FAILURE =
            new IllegalStateException("Simulated outbox persistence failure");

    @Autowired
    @Qualifier("failingDecisionService")
    private ReservationDecisionService decisionService;
    @Autowired
    private StockRepository stockRepository;
    @Autowired
    private ReservationDecisionRepository decisionRepository;
    @Autowired
    private ReservationOutboxRepository outboxRepository;

    @Test
    void rollsBackStockAndDecisionWhenOutboxPersistenceFails() {
        UUID orderId = UUID.randomUUID();
        String sku = "ROLLBACK-" + orderId;
        Stock stock = new Stock();
        stock.setSku(sku);
        stock.setAvailableQuantity(10L);
        stockRepository.save(stock);

        try {
            RuntimeException failure = assertThrows(RuntimeException.class,
                    () -> decisionService.makeDecision(new ReservationRequest(orderId, 3L, sku)));
            assertSame(OUTBOX_FAILURE, failure);

            // These reads run after the service transaction has rolled back.
            assertEquals(10L, stockRepository.findById(sku).orElseThrow().getAvailableQuantity());
            assertFalse(decisionRepository.existsById(orderId));
            assertFalse(outboxRepository.existsById(orderId));
        } finally {
            outboxRepository.deleteById(orderId);
            decisionRepository.deleteById(orderId);
            stockRepository.deleteById(sku);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailureConfiguration {
        @Bean
        ReservationDecisionService failingDecisionService(ReservationDecisionRepository repository,
                StockService stockService, DecisionMapper mapper, EntityManagerFactory factory) {
            EntityManager real = SharedEntityManagerCreator.createSharedEntityManager(factory);
            EntityManager failing = mock(EntityManager.class, AdditionalAnswers.delegatesTo(real));
            doAnswer(invocation -> {
                Object entity = invocation.getArgument(0);
                if (entity instanceof ReservationOutbox) {
                    // Execute the pending decision insert and stock update before failing.
                    // Flush is not commit: both must still roll back.
                    real.flush();
                    throw OUTBOX_FAILURE;
                }
                real.persist(entity);
                return null;
            }).when(failing).persist(any());
            // Spring manages this test-only bean, including its transactional proxy.
            return new ReservationDecisionService(repository, stockService, mapper, failing);
        }
    }
}
