package com.stockpulse.controller;

import com.stockpulse.dto.SimulationReport;
import com.stockpulse.dto.SimulationRequest;
import com.stockpulse.service.FlashSaleSimulatorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/simulator")
@Tag(name = "Concurrency Simulator", description = "Prueba de estres en vivo con Java 21 Virtual Threads")
public class SimulatorController {

    private final FlashSaleSimulatorService simulatorService;

    public SimulatorController(FlashSaleSimulatorService simulatorService) {
        this.simulatorService = simulatorService;
    }

    @PostMapping("/flash-sale")
    @Operation(
            summary = "Ejecutar Flash Sale concurrente",
            description = "Lanza N Virtual Threads al mismo instante sobre un producto para demostrar 0 sobreventas con @Version."
    )
    public ResponseEntity<SimulationReport> runFlashSale(@Valid @RequestBody SimulationRequest request) {
        return ResponseEntity.ok(simulatorService.runFlashSale(request));
    }
}
