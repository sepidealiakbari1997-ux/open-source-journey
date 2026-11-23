package com.pipita.inventory.reservation;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.pipita.inventory.reservation.dto.ReservationRequest;
import com.pipita.inventory.reservation.dto.ReservationResponse;

@Service
public class ReservationService {
    private final ReservationDecisionService reservationDecisionService;

    public ReservationService(ReservationDecisionService reservationDecisionService) {
        this.reservationDecisionService = reservationDecisionService;
    }

    @Transactional(propagation = Propagation.NEVER)
    public ReservationResponse reserveOrRetrieve(ReservationRequest request) {
        try {
            return reservationDecisionService.makeDecision(request);
        } catch (DataIntegrityViolationException exception) {
            if (!isDuplicateDecision(exception)) {
                throw exception;
            }
            // makeDecision's transaction has rolled back before this fresh read.
            return reservationDecisionService.retrieveDecision(request.orderId())
                    .orElseThrow(() -> exception);
        }
    }

    private boolean isDuplicateDecision(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())
                    && "reservation_decision_pkey".equals(violation.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
