package com.pipita.inventory.stock;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import com.pipita.inventory.stock.constant.StockReservationResult;

@Service
public class StockService {

    private final StockRepository repository;

    public StockService(StockRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public StockReservationResult reserve(String sku, long quantity) {
        if (quantity <= 0)
            throw new IllegalArgumentException("Quantity must be more than 0");
        Stock stock = repository.findBySkuForUpdate(sku).orElse(null);
        if (stock == null)
            return StockReservationResult.UNKNOWN_SKU;
        if (stock.getAvailableQuantity() < quantity)
            return StockReservationResult.INSUFFICIENT_STOCK;
        stock.setAvailableQuantity(stock.getAvailableQuantity() - quantity);
        return StockReservationResult.RESERVED;
    }

}
