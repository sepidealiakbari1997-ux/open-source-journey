package com.pipita.inventory.reservation.mapper;

import org.springframework.stereotype.Component;

import com.pipita.inventory.reservation.ReservationDecision;
import com.pipita.inventory.reservation.dto.ReservationRequest;
import com.pipita.inventory.reservation.dto.ReservationResponse;

@Component
public class DecisionMapper {
    public ReservationResponse toDto(ReservationDecision decision) {
        return new ReservationResponse(decision.getOrderId(), decision.getStatus().name(),
                decision.getRejectionReason() == null ? null : decision.getRejectionReason().name());
    }
    public ReservationDecision toEntity(ReservationRequest request) {
        ReservationDecision decision = new ReservationDecision();
        decision.setOrderId(request.orderId());
        decision.setQuantity(request.quantity());
        decision.setSku(request.sku());
        return decision;
    }
}
