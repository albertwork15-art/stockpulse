package com.stockpulse;

import com.stockpulse.dto.CreateOrderRequest;
import com.stockpulse.dto.OrderResponse;
import com.stockpulse.dto.ProductResponse;
import com.stockpulse.repository.OrderRecordRepository;
import com.stockpulse.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class IdempotencyTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRecordRepository orderRecordRepository;

    @BeforeEach
    void resetInventory() {
        orderService.resetDemoStock();
    }

    @Test
    void duplicateIdempotencyKey_shouldReplayOrderWithoutDeductingStockTwice() {
        ProductResponse product = orderService.listProducts().get(0);
        String key = "idem-" + UUID.randomUUID();
        CreateOrderRequest request = new CreateOrderRequest(product.id(), 2);

        OrderResponse first = orderService.placeOrder(key, request);
        OrderResponse replay = orderService.placeOrder(key, request);

        assertThat(first.replayed()).isFalse();
        assertThat(replay.replayed()).isTrue();
        assertThat(replay.id()).isEqualTo(first.id());
        assertThat(orderRecordRepository.count()).isEqualTo(1);

        ProductResponse after = orderService.listProducts().get(0);
        assertThat(after.stock()).isEqualTo(product.initialStock() - 2);
    }
}
