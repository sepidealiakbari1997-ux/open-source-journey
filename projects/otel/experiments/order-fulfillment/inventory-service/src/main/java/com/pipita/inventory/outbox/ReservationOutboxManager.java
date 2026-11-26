package com.pipita.inventory.outbox;

import java.time.Duration;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.pipita.inventory.event.InventoryReserved;
import com.pipita.inventory.messaging.InventoryReservedPublisher;

@Service
public class ReservationOutboxManager {

    private final InventoryReservedPublisher publisher;
    private final ReservationOutboxService outboxService;
    private final ReservationOutboxRepository outboxRepository;
    private static final Logger log = LoggerFactory.getLogger(ReservationOutboxManager.class);

    public ReservationOutboxManager(InventoryReservedPublisher publisher, ReservationOutboxService outboxService,
            ReservationOutboxRepository outboxRepository) {
        this.publisher = publisher;
        this.outboxService = outboxService;
        this.outboxRepository = outboxRepository;
    }

    @Transactional(propagation = Propagation.NEVER)
    public void handleOutboxes() throws InterruptedException {
        List<InventoryReserved> eventBatch = outboxService.claimAvailableOutboxes(10, Duration.ofMinutes(1));
        if (eventBatch.isEmpty())
            return;
        for (InventoryReserved event : eventBatch) {
            try {
                publisher.publish(event);
                outboxRepository.deleteById(event.orderId());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw e;
            } catch (Exception e) {
                log.error("Failed to publish or remove outbox entry for order {}",
                        event.orderId(), e);
            }
        }
    }
}
