package com.pipita.inventory.reservation;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;

@Entity
@Table(name = "reservation_outbox")
public class ReservationOutbox {

    @Id
    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private ReservationDecision decision;

    public UUID getOrderId() {
        return orderId;
    }

    public ReservationDecision getDecision() {
        return decision;
    }

    public void setDecision(ReservationDecision decision) {
        this.decision = decision;
    }
}
