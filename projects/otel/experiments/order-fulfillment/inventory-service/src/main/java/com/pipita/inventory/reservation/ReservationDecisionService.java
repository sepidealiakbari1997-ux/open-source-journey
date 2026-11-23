package com.pipita.inventory.reservation;

import org.springframework.stereotype.Service;

import com.pipita.inventory.reservation.constant.RejectionReason;
import com.pipita.inventory.reservation.constant.ReservationStatus;
import com.pipita.inventory.reservation.dto.ReservationRequest;
import com.pipita.inventory.reservation.dto.ReservationResponse;
import com.pipita.inventory.reservation.mapper.DecisionMapper;
import com.pipita.inventory.stock.StockService;
import com.pipita.inventory.stock.constant.StockReservationResult;

import jakarta.transaction.Transactional;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;

@Service
public class ReservationDecisionService {

    private final ReservationDecisionRepository repository;
    private final StockService stockService;
    private final DecisionMapper mapper;
    private final EntityManager entityManager;

    public ReservationDecisionService(ReservationDecisionRepository repository, StockService stockService,
            DecisionMapper mapper, EntityManager entityManager) {
        this.repository = repository;
        this.stockService = stockService;
        this.mapper = mapper;
        this.entityManager = entityManager;
    }

    @Transactional
    public ReservationResponse makeDecision(ReservationRequest request) {
        Optional<ReservationDecision> existingDecision = repository.findById(request.orderId());
        if (existingDecision.isPresent()) {
            return mapper.toDto(existingDecision.get());
        }

        ReservationDecision decision = mapper.toEntity(request);
        StockReservationResult result = stockService.reserve(request.sku(), request.quantity());
        applyResult(decision, result);

        // New decisions must be inserted, never merged into a concurrent decision.
        entityManager.persist(decision);
        if (decision.getStatus() == ReservationStatus.RESERVED) {
            persistOutbox(decision);
        }
        return mapper.toDto(decision);
    }

    private void applyResult(ReservationDecision decision, StockReservationResult result) {
        RejectionReason rejectionReason = switch (result) {
            case RESERVED -> null;
            case UNKNOWN_SKU -> RejectionReason.UNKNOWN_SKU;
            case INSUFFICIENT_STOCK -> RejectionReason.INSUFFICIENT_STOCK;
        };
        decision.setRejectionReason(rejectionReason);
        decision.setStatus(rejectionReason == null
                ? ReservationStatus.RESERVED
                : ReservationStatus.REJECTED);
    }

    private void persistOutbox(ReservationDecision decision) {
        ReservationOutbox outbox = new ReservationOutbox();
        outbox.setDecision(decision);
        entityManager.persist(outbox);
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Optional<ReservationResponse> retrieveDecision(UUID orderId) {
        return repository.findById(orderId).map(mapper::toDto);
    }

}
