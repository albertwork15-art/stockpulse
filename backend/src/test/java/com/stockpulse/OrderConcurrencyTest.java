package com.stockpulse;

import com.stockpulse.dto.ProductResponse;
import com.stockpulse.dto.SimulationReport;
import com.stockpulse.dto.SimulationRequest;
import com.stockpulse.repository.OrderRecordRepository;
import com.stockpulse.service.FlashSaleSimulatorService;
import com.stockpulse.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class OrderConcurrencyTest {

    @Autowired
    private FlashSaleSimulatorService simulatorService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRecordRepository orderRecordRepository;

    @BeforeEach
    void resetInventory() {
        orderService.resetDemoStock();
    }

    @Test
    void flashSaleWith25VirtualThreads_shouldNeverOversellStock() {
        List<ProductResponse> products = orderService.listProducts();
        ProductResponse target = products.get(0); // stock inicial = 8
        int initialStock = target.initialStock();
        int concurrentBuyers = 25;

        SimulationReport report = simulatorService.runFlashSale(
                new SimulationRequest(target.id(), concurrentBuyers)
        );

        assertThat(report.confirmedOrders()).isEqualTo(initialStock);
        assertThat(report.rejectedOutOfStock()).isEqualTo(concurrentBuyers - initialStock);
        assertThat(report.remainingStock()).isZero();
        assertThat(orderRecordRepository.count()).isEqualTo(initialStock);
    }
}
