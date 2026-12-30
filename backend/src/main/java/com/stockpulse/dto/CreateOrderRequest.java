package com.stockpulse.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateOrderRequest(
        @NotNull(message = "productId es obligatorio")
        Long productId,

        @NotNull(message = "quantity es obligatorio")
        @Min(value = 1, message = "La cantidad minima es 1")
        @Max(value = 20, message = "La cantidad maxima por orden es 20")
        Integer quantity
) {
}
