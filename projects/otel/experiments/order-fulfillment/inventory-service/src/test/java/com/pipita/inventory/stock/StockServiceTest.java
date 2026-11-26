package com.pipita.inventory.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.pipita.inventory.support.InventoryIntegrationTest;

class StockServiceTest extends InventoryIntegrationTest {
    @Autowired private StockService service;

    @Test
    void reservesRequestedQuantity() {
        saveStock(10);
        assertEquals(StockReservationResult.RESERVED, service.reserve(sku, 3));
        assertStock(7);
    }

    @Test
    void rejectsReservationWhenStockIsInsufficient() {
        saveStock(10);
        assertEquals(StockReservationResult.INSUFFICIENT_STOCK, service.reserve(sku, 11));
        assertStock(10);
    }

    @Test
    void preventsOversellingWhenReservationsCompete() {
        saveStock(11);

        var outcomes = concurrently(10, () -> service.reserve(sku, 2));
        var results = outcomes.stream().map(outcome -> outcome.requireSuccess()).toList();

        assertEquals(5L, results.stream().filter(result -> result == StockReservationResult.RESERVED).count());
        assertEquals(5L, results.stream().filter(result -> result == StockReservationResult.INSUFFICIENT_STOCK).count());
        assertStock(1);
    }
}
