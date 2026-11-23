package com.pipita.inventory.reservation.dto;

import java.util.UUID;

public record ReservationResponse(UUID orderId, String status, String rejectionReason) {

}
