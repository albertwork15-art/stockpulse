package com.stockpulse;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockpulse.controller.OrderController;
import com.stockpulse.domain.OrderStatus;
import com.stockpulse.dto.CreateOrderRequest;
import com.stockpulse.dto.OrderResponse;
import com.stockpulse.exception.GlobalExceptionHandler;
import com.stockpulse.exception.InsufficientStockException;
import com.stockpulse.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = OrderController.class)
@Import(GlobalExceptionHandler.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OrderService orderService;

    @Test
    void createOrder_shouldReturn201OnFreshRequestAnd200OnReplay() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(1L, 1);
        OrderResponse created = new OrderResponse(
                10L, "key-1", 1L, "GPU-RTX-5090", 1, new BigDecimal("1999.00"),
                OrderStatus.CONFIRMED, 0, false, LocalDateTime.now()
        );
        OrderResponse replayed = new OrderResponse(
                10L, "key-1", 1L, "GPU-RTX-5090", 1, new BigDecimal("1999.00"),
                OrderStatus.CONFIRMED, 0, true, LocalDateTime.now()
        );

        when(orderService.placeOrder(eq("key-1"), any(CreateOrderRequest.class)))
                .thenReturn(created)
                .thenReturn(replayed);

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.replayed").value(false));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replayed").value(true));
    }

    @Test
    void createOrder_shouldReturnRfc7807ProblemDetailOnInsufficientStock() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(1L, 5);
        when(orderService.placeOrder(eq("key-2"), any(CreateOrderRequest.class)))
                .thenThrow(new InsufficientStockException(1L, "GPU-RTX-5090", 2, 5));

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Stock insuficiente"))
                .andExpect(jsonPath("$.availableStock").value(2))
                .andExpect(jsonPath("$.requestedQuantity").value(5));
    }

    @Test
    void createOrder_shouldReturn400WhenIdempotencyHeaderMissing() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(1L, 1);

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud invalida"));
    }

    @Test
    void createOrder_shouldReturn400WithFieldErrorsWhenQuantityInvalid() throws Exception {
        CreateOrderRequest request = new CreateOrderRequest(1L, 0);

        mockMvc.perform(post("/api/v1/orders")
                        .header("Idempotency-Key", "key-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
    }
}
