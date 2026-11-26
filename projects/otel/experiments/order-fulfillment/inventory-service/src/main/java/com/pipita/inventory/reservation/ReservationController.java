package com.pipita.inventory.reservation;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pipita.inventory.reservation.dto.ReservationRequest;
import com.pipita.inventory.reservation.dto.ReservationResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("reservations")
public class ReservationController {

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping
    public ReservationResponse reserve(@RequestBody @Valid ReservationRequest request) {
        return service.reserveOrRetrieve(request);
    }
}
