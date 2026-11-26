package com.pipita.inventory.reservation.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ReservationRequest(@NotNull UUID orderId, @NotNull @Positive Long quantity, @NotBlank @Size(max = 100) String sku) {
}
