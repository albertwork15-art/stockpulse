package com.stockpulse.dto;

public record SimulationReport(
        Long productId,
        String productSku,
        int concurrentBuyers,
        int confirmedOrders,
        int rejectedOutOfStock,
        int optimisticLockRetries,
        int remainingStock,
        long elapsedMs
) {
}
