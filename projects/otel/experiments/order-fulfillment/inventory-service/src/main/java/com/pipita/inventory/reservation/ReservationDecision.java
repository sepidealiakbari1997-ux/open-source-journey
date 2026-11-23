package com.pipita.inventory.reservation;

import java.util.UUID;

import com.pipita.inventory.reservation.constant.RejectionReason;
import com.pipita.inventory.reservation.constant.ReservationStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "RESERVATION_DECISION")
public class ReservationDecision {
    @Id
    @Column(name = "ORDER_ID", nullable = false)
    private UUID orderId;
    @Column(name = "SKU", nullable = false, length = 100)
    private String sku;
    @Column(name = "QUANTITY", nullable = false)
    private Long quantity;
    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false)
    private ReservationStatus status;
    @Enumerated(EnumType.STRING)
    @Column(name = "REJECTION_REASON")
    private RejectionReason rejectionReason;

    public UUID getOrderId() {
        return orderId;
    }

    public String getSku() {
        return sku;
    }

    public Long getQuantity() {
        return quantity;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public void setOrderId(UUID orderId) {
        this.orderId = orderId;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public void setQuantity(Long quantity) {
        this.quantity = quantity;
    }

    public void setStatus(ReservationStatus status) {
        this.status = status;
    }

    public RejectionReason getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(RejectionReason rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

}
