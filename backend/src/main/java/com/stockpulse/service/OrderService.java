package com.stockpulse.service;

import com.stockpulse.domain.OrderRecord;
import com.stockpulse.domain.OrderStatus;
import com.stockpulse.domain.Product;
import com.stockpulse.dto.CreateOrderRequest;
import com.stockpulse.dto.OrderResponse;
import com.stockpulse.dto.ProductResponse;
import com.stockpulse.dto.StockEvent;
import com.stockpulse.exception.InsufficientStockException;
import com.stockpulse.exception.ResourceNotFoundException;
import com.stockpulse.repository.OrderRecordRepository;
import com.stockpulse.repository.ProductRepository;
import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class OrderService {

    private static final int MAX_OPTIMISTIC_RETRIES = 30;

    private final ProductRepository productRepository;
    private final OrderRecordRepository orderRecordRepository;
    private final EventStreamService eventStreamService;
    private final TransactionTemplate requiresNewTx;

    public OrderService(
            ProductRepository productRepository,
            OrderRecordRepository orderRecordRepository,
            EventStreamService eventStreamService,
            PlatformTransactionManager transactionManager
    ) {
        this.productRepository = productRepository;
        this.orderRecordRepository = orderRecordRepository;
        this.eventStreamService = eventStreamService;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listProducts() {
        return productRepository.findAllByOrderByIdAsc()
                .stream()
                .map(ProductResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listRecentOrders() {
        return orderRecordRepository.findTop30ByOrderByCreatedAtDesc()
                .stream()
                .map(record -> OrderResponse.fromEntity(record, false))
                .toList();
    }

    public List<ProductResponse> resetDemoStock() {
        List<ProductResponse> updated = requiresNewTx.execute(status -> {
            orderRecordRepository.deleteAll();
            List<Product> products = productRepository.findAllByOrderByIdAsc();
            products.forEach(Product::resetStock);
            return productRepository.saveAllAndFlush(products)
                    .stream()
                    .map(ProductResponse::fromEntity)
                    .toList();
        });

        eventStreamService.publish(StockEvent.of(
                "STOCK_RESET",
                null,
                null,
                null,
                null,
                "Inventario restaurado a stock inicial"
        ));
        return updated;
    }

    public OrderResponse placeOrder(String rawIdempotencyKey, CreateOrderRequest request) {
        if (rawIdempotencyKey == null || rawIdempotencyKey.isBlank()) {
            throw new IllegalArgumentException("El header Idempotency-Key es obligatorio y no puede estar vacio.");
        }
        String idempotencyKey = rawIdempotencyKey.trim();

        Optional<OrderRecord> existingBeforeTx = orderRecordRepository.findByIdempotencyKey(idempotencyKey);
        if (existingBeforeTx.isPresent()) {
            return replayOrder(existingBeforeTx.get());
        }

        for (int attempt = 0; attempt <= MAX_OPTIMISTIC_RETRIES; attempt++) {
            final int currentRetries = attempt;
            try {
                OrderAttemptResult result = requiresNewTx.execute(status ->
                        attemptSingleOrder(idempotencyKey, request, currentRetries)
                );

                if (result == null) {
                    throw new IllegalStateException("No se pudo completar la transaccion de la orden.");
                }

                if (result.replayed()) {
                    return replayOrder(result.order());
                }

                OrderRecord saved = result.order();
                eventStreamService.publish(StockEvent.of(
                        "ORDER_CONFIRMED",
                        saved.getProductId(),
                        saved.getProductSku(),
                        result.remainingStock(),
                        result.productVersion(),
                        "Orden #" + saved.getId() + " confirmada (" + saved.getQuantity() + " u.)"
                                + (saved.getRetries() > 0 ? " tras " + saved.getRetries() + " reintentos @Version" : "")
                ));
                return OrderResponse.fromEntity(saved, false);

            } catch (ObjectOptimisticLockingFailureException | OptimisticLockException ex) {
                if (attempt == MAX_OPTIMISTIC_RETRIES) {
                    throw new IllegalStateException(
                            "Alta contencion de concurrencia al actualizar stock tras " + MAX_OPTIMISTIC_RETRIES + " reintentos.",
                            ex
                    );
                }
                backoffJitter();
            } catch (DataIntegrityViolationException ex) {
                Optional<OrderRecord> concurrentExisting = orderRecordRepository.findByIdempotencyKey(idempotencyKey);
                if (concurrentExisting.isPresent()) {
                    return replayOrder(concurrentExisting.get());
                }
                throw ex;
            } catch (InsufficientStockException ex) {
                eventStreamService.publish(StockEvent.of(
                        "ORDER_REJECTED",
                        ex.getProductId(),
                        ex.getSku(),
                        ex.getAvailableStock(),
                        null,
                        "Orden rechazada por stock insuficiente (" + ex.getSku() + ")"
                ));
                throw ex;
            }
        }

        throw new IllegalStateException("Estado inesperado al procesar la orden.");
    }

    private OrderAttemptResult attemptSingleOrder(
            String idempotencyKey,
            CreateOrderRequest request,
            int retries
    ) {
        Optional<OrderRecord> existing = orderRecordRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return new OrderAttemptResult(existing.get(), true, null, null);
        }

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + request.productId()));

        if (product.getStock() < request.quantity()) {
            throw new InsufficientStockException(
                    product.getId(),
                    product.getSku(),
                    product.getStock(),
                    request.quantity()
            );
        }

        product.deductStock(request.quantity());
        Product savedProduct = productRepository.saveAndFlush(product);

        BigDecimal total = product.getPrice().multiply(BigDecimal.valueOf(request.quantity()));
        OrderRecord record = new OrderRecord(
                idempotencyKey,
                savedProduct.getId(),
                savedProduct.getSku(),
                request.quantity(),
                total,
                OrderStatus.CONFIRMED,
                retries
        );
        OrderRecord savedOrder = orderRecordRepository.saveAndFlush(record);

        return new OrderAttemptResult(savedOrder, false, savedProduct.getStock(), savedProduct.getVersion());
    }

    private OrderResponse replayOrder(OrderRecord existing) {
        eventStreamService.publish(StockEvent.of(
                "IDEMPOTENT_REPLAY",
                existing.getProductId(),
                existing.getProductSku(),
                null,
                null,
                "Replay idempotente detectado para clave " + existing.getIdempotencyKey() + " (orden #" + existing.getId() + ")"
        ));
        return OrderResponse.fromEntity(existing, true);
    }

    private void backoffJitter() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(3, 18));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private record OrderAttemptResult(
            OrderRecord order,
            boolean replayed,
            Integer remainingStock,
            Long productVersion
    ) {
    }
}
