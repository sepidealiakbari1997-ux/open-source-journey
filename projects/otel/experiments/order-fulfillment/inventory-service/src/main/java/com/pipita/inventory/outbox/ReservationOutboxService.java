package com.pipita.inventory.outbox;

import java.time.Instant;
import java.time.temporal.TemporalAmount;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pipita.inventory.event.InventoryReserved;

@Service
public class ReservationOutboxService {

    private final ReservationOutboxRepository repository;

    public ReservationOutboxService(ReservationOutboxRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public List<InventoryReserved> claimAvailableOutboxes(int batchSize, TemporalAmount claimDuration) {

        List<ReservationOutbox> events = repository.findAndLockAvailableOutboxes(PageRequest.of(0, batchSize));
        if (events.size() == 0)
            return new ArrayList<>();
        Instant claimedUntil = repository.getDatabaseTime()
                .toInstant()
                .plus(claimDuration);
        for (ReservationOutbox event : events)
            event.setClaimedUntil(claimedUntil);
        return events.stream().map((e) -> new InventoryReserved(e.getDecision().getOrderId(), e.getDecision().getSku(),
                e.getDecision().getQuantity())).collect(Collectors.toList());
    }
}
