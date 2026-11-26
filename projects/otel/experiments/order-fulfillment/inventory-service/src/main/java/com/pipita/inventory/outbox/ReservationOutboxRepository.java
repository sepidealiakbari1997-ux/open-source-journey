package com.pipita.inventory.outbox;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

public interface ReservationOutboxRepository extends JpaRepository<ReservationOutbox, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints({
            @QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2")
    })
    @Query("""
            SELECT e
            FROM ReservationOutbox e
            WHERE e.claimedUntil IS NULL
               OR e.claimedUntil <= CURRENT_TIMESTAMP
            """)
    List<ReservationOutbox> findAndLockAvailableOutboxes(Pageable pageable);

    @Query("SELECT CURRENT_TIMESTAMP")
    Timestamp getDatabaseTime();

}
