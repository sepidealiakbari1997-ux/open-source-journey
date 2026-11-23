package com.pipita.inventory;

public class GlobalException {
    public static class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(String errMsg) {
            super(errMsg);
        }
    }
}
