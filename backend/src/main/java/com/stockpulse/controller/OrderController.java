package com.stockpulse.controller;

import com.stockpulse.dto.CreateOrderRequest;
import com.stockpulse.dto.OrderResponse;
import com.stockpulse.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders", description = "Creacion de ordenes idempotentes con Optimistic Locking")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(
            summary = "Crear orden con proteccion de idempotencia",
            description = "Requiere el header Idempotency-Key. Si la clave ya fue procesada devuelve 200 OK con replayed=true sin descontar stock nuevamente."
    )
    public ResponseEntity<OrderResponse> createOrder(
            @Parameter(description = "Clave unica de idempotencia por intento de compra", example = "550e8400-e29b-41d4-a716-446655440000")
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request
    ) {
        OrderResponse response = orderService.placeOrder(idempotencyKey, request);
        HttpStatus status = response.replayed() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping
    @Operation(summary = "Listar ultimas 30 ordenes")
    public ResponseEntity<List<OrderResponse>> listRecentOrders() {
        return ResponseEntity.ok(orderService.listRecentOrders());
    }
}
