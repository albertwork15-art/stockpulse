package com.stockpulse.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SimulationRequest(
        @NotNull(message = "productId es obligatorio")
        Long productId,

        @Min(value = 2, message = "Minimo 2 compradores concurrentes")
        @Max(value = 50, message = "Maximo 50 compradores concurrentes")
        int concurrentBuyers
) {
}
