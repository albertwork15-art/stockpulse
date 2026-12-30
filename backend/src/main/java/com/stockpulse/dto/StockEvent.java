package com.stockpulse.dto;

import java.time.Instant;

public record StockEvent(
        String type,
        Long productId,
        String productSku,
        Integer remainingStock,
        Long version,
        String message,
        Instant timestamp
) {
    public static StockEvent of(
            String type,
            Long productId,
            String productSku,
            Integer remainingStock,
            Long version,
            String message
    ) {
        return new StockEvent(type, productId, productSku, remainingStock, version, message, Instant.now());
    }
}
