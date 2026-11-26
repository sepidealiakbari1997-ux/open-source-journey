package com.pipita.inventory.job;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.pipita.inventory.outbox.ReservationOutboxManager;

@Service
@ConditionalOnProperty(name = "inventory.outbox.scheduling.enabled", havingValue = "true")
public class OutboxScheduler {
    private final ReservationOutboxManager manager;

    public OutboxScheduler(ReservationOutboxManager manager) {
        this.manager = manager;
    }

    @Scheduled(fixedDelay = 5000)
    public void run() throws InterruptedException {
        manager.handleOutboxes();
    }
}
