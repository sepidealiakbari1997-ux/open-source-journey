package com.pipita.inventory.outbox;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import com.pipita.inventory.reservation.ReservationDecision;

@Entity
@Table(name = "reservation_outbox")
public class ReservationOutbox {

    @Id
    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "claimed_until")
    private Instant claimedUntil;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private ReservationDecision decision;

    public UUID getOrderId() {
        return orderId;
    }

    public Instant getClaimedUntil() {
        return claimedUntil;
    }

    public void setClaimedUntil(Instant claimedUntil) {
        this.claimedUntil = claimedUntil;
    }

    public ReservationDecision getDecision() {
        return decision;
    }

    public void setDecision(ReservationDecision decision) {
        this.decision = decision;
    }
}
