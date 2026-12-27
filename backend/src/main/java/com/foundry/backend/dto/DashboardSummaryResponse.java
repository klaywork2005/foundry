package com.foundry.backend.dto;

import com.foundry.backend.entity.OrderStatus;

import java.math.BigDecimal;
import java.util.List;

public record DashboardSummaryResponse(
        long totalOrders,
        long openOrders,
        long totalItems,
        long inProductionItems,
        long availableItems,
        long soldItems,
        BigDecimal totalRevenue,
        BigDecimal totalProductionCost,
        BigDecimal grossProfit,
        List<RecentOrderSummary> recentOrders
) {
    public record RecentOrderSummary(
            Long id,
            String orderNumber,
            OrderStatus status,
            BigDecimal totalAmount
    ) {
    }
}
