package com.foundry.backend.dto;

import com.foundry.backend.entity.Order;
import com.foundry.backend.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        String channel,
        OrderStatus status,
        BigDecimal totalAmount,
        LocalDateTime orderedAt,
        List<OrderItemResponse> items,
        OrderDetails details,
        String history
) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getChannel(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getOrderedAt(),
                order.getItems().stream().map(OrderItemResponse::from).toList(),
                order.getDetails(),
                order.getHistory());
    }
}
