package com.stockpulse.controller;

import com.stockpulse.dto.ProductResponse;
import com.stockpulse.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products", description = "Catalogo de inventario con control de version optimista (@Version)")
public class ProductController {

    private final OrderService orderService;

    public ProductController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @Operation(summary = "Listar productos e inventario en vivo")
    public ResponseEntity<List<ProductResponse>> listProducts() {
        return ResponseEntity.ok(orderService.listProducts());
    }

    @PostMapping("/reset")
    @Operation(summary = "Restaurar inventario inicial y limpiar ordenes")
    public ResponseEntity<List<ProductResponse>> resetStock() {
        return ResponseEntity.ok(orderService.resetDemoStock());
    }
}
