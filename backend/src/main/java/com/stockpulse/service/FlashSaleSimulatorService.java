package com.stockpulse.service;

import com.stockpulse.domain.Product;
import com.stockpulse.dto.CreateOrderRequest;
import com.stockpulse.dto.OrderResponse;
import com.stockpulse.dto.SimulationReport;
import com.stockpulse.dto.SimulationRequest;
import com.stockpulse.dto.StockEvent;
import com.stockpulse.exception.InsufficientStockException;
import com.stockpulse.exception.ResourceNotFoundException;
import com.stockpulse.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class FlashSaleSimulatorService {

    private final OrderService orderService;
    private final ProductRepository productRepository;
    private final EventStreamService eventStreamService;

    public FlashSaleSimulatorService(
            OrderService orderService,
            ProductRepository productRepository,
            EventStreamService eventStreamService
    ) {
        this.orderService = orderService;
        this.productRepository = productRepository;
        this.eventStreamService = eventStreamService;
    }

    public SimulationReport runFlashSale(SimulationRequest request) {
        Product initial = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + request.productId()));

        int buyers = request.concurrentBuyers();
        CountDownLatch readyGate = new CountDownLatch(buyers);
        CountDownLatch startGate = new CountDownLatch(1);

        AtomicInteger confirmed = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        AtomicInteger totalRetries = new AtomicInteger();

        long startedAt = System.nanoTime();

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> tasks = new ArrayList<>(buyers);
            for (int i = 0; i < buyers; i++) {
                tasks.add(executor.submit(() -> {
                    readyGate.countDown();
                    try {
                        startGate.await();
                        String key = "flash-" + UUID.randomUUID();
                        OrderResponse response = orderService.placeOrder(
                                key,
                                new CreateOrderRequest(request.productId(), 1)
                        );
                        confirmed.incrementAndGet();
                        totalRetries.addAndGet(response.retries());
                    } catch (InsufficientStockException ex) {
                        rejected.incrementAndGet();
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }

            readyGate.await();
            startGate.countDown();

            for (Future<?> task : tasks) {
                task.get();
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Error durante la simulacion de concurrencia: " + ex.getMessage(), ex);
        }

        long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L;
        Product after = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + request.productId()));

        SimulationReport report = new SimulationReport(
                after.getId(),
                initial.getSku(),
                buyers,
                confirmed.get(),
                rejected.get(),
                totalRetries.get(),
                after.getStock(),
                elapsedMs
        );

        eventStreamService.publish(StockEvent.of(
                "FLASH_SALE_FINISHED",
                after.getId(),
                after.getSku(),
                after.getStock(),
                after.getVersion(),
                "Flash Sale (" + buyers + " Virtual Threads): "
                        + confirmed.get() + " confirmadas, "
                        + rejected.get() + " sin stock, "
                        + totalRetries.get() + " reintentos @Version en " + elapsedMs + " ms"
        ));

        return report;
    }
}
