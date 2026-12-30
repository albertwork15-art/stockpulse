package com.stockpulse.dto;

import com.stockpulse.domain.OrderRecord;
import com.stockpulse.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderResponse(
        Long id,
        String idempotencyKey,
        Long productId,
        String productSku,
        Integer quantity,
        BigDecimal totalAmount,
        OrderStatus status,
        Integer retries,
        boolean replayed,
        LocalDateTime createdAt
) {
    public static OrderResponse fromEntity(OrderRecord record, boolean replayed) {
        return new OrderResponse(
                record.getId(),
                record.getIdempotencyKey(),
                record.getProductId(),
                record.getProductSku(),
                record.getQuantity(),
                record.getTotalAmount(),
                record.getStatus(),
                record.getRetries(),
                replayed,
                record.getCreatedAt()
        );
    }
}
