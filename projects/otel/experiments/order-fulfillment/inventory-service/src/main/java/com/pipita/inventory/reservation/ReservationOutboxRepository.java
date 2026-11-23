package com.pipita.inventory.reservation;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationOutboxRepository extends JpaRepository<ReservationOutbox, UUID> {

}
