package com.foundry.backend.controller;

import com.foundry.backend.dto.CreateOrderRequest;
import com.foundry.backend.dto.OrderItemResponse;
import com.foundry.backend.dto.OrderResponse;
import com.foundry.backend.entity.OrderStatus;
import com.foundry.backend.service.InvalidStateTransitionException;
import com.foundry.backend.service.OrderService;
import com.foundry.backend.service.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@WithMockUser(roles = "OWNER")
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @Test
    void shouldCreateOrderAndReturn201() throws Exception {
        when(orderService.createOrder(any(CreateOrderRequest.class)))
                .thenReturn(sampleOrder(OrderStatus.NEW));

        mockMvc.perform(post("/api/orders")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "orderNumber": "ORD-1001",
                                  "channel": "ETSY",
                                  "physicalItemIds": [1]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value("ORD-1001"))
                .andExpect(jsonPath("$.totalAmount").value(60.00));
    }

    @Test
    void shouldReturn400WhenOrderRequestIsInvalid() throws Exception {
        mockMvc.perform(post("/api/orders")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "orderNumber": "",
                                  "channel": "",
                                  "physicalItemIds": []
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.orderNumber").exists())
                .andExpect(jsonPath("$.fieldErrors.channel").exists())
                .andExpect(jsonPath("$.fieldErrors.physicalItemIds").exists());
    }

    @Test
    void shouldReturn404WhenOrderIsMissing() throws Exception {
        when(orderService.getOrder(999L))
                .thenThrow(new ResourceNotFoundException("Order not found: 999"));

        mockMvc.perform(get("/api/orders/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void shouldReturn409ForInvalidOrderTransition() throws Exception {
        when(orderService.updateOrderStatus(1L, OrderStatus.SHIPPED))
                .thenThrow(new InvalidStateTransitionException("Cannot move order ORD-1001 from NEW to SHIPPED."));

        mockMvc.perform(patch("/api/orders/1/status")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "status": "SHIPPED" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    private static OrderResponse sampleOrder(OrderStatus status) {
        return new OrderResponse(
                1L,
                "ORD-1001",
                "ETSY",
                status,
                new BigDecimal("60.00"),
                LocalDateTime.of(2026, 12, 26, 17, 0),
                List.of(new OrderItemResponse(
                        1L, 1L, "DRG-10-BRZ-0001", "Articulated Dragon",
                        10, "Handpainted Bronze", new BigDecimal("60.00"))), null, null);
    }
}
