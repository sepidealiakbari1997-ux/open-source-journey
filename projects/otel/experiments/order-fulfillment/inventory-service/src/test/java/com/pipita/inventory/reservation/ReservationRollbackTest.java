package com.pipita.inventory.reservation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;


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

import com.pipita.inventory.outbox.ReservationOutbox;
import com.pipita.inventory.support.InventoryIntegrationTest;
import com.pipita.inventory.stock.StockService;

@SpringBootTest
@ActiveProfiles("test")
@Import(ReservationRollbackTest.FailureConfiguration.class)
class ReservationRollbackTest extends InventoryIntegrationTest {

    private static final RuntimeException OUTBOX_FAILURE =
            new IllegalStateException("Simulated outbox persistence failure");

    @Autowired
    @Qualifier("failingDecisionService")
    private ReservationDecisionService decisionService;
    @Test
    void rollsBackStockAndDecisionWhenOutboxPersistenceFails() {
        saveStock(10);
        var request = request(3);

        RuntimeException failure = assertThrows(RuntimeException.class,
                () -> decisionService.makeDecision(request));

        assertSame(OUTBOX_FAILURE, failure);
        // These reads run after the service transaction has rolled back.
        assertStock(10);
        assertFalse(decisionRepository.existsById(request.orderId()));
        assertNoOutbox(request.orderId());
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
