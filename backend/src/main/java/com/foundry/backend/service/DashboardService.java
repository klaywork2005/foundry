package com.foundry.backend.service;

import com.foundry.backend.dto.DashboardSummaryResponse;
import com.foundry.backend.dto.DashboardSummaryResponse.RecentOrderSummary;
import com.foundry.backend.entity.OrderStatus;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.repository.OrderItemRepository;
import com.foundry.backend.repository.OrderRepository;
import com.foundry.backend.repository.PhysicalItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class DashboardService {

    private static final List<OrderStatus> OPEN_ORDER_STATUSES = List.of(
            OrderStatus.NEW, OrderStatus.IN_PROGRESS, OrderStatus.READY_TO_SHIP);

    private static final List<PhysicalItemStatus> IN_PRODUCTION_STATUSES = List.of(
            PhysicalItemStatus.PRINTING,
            PhysicalItemStatus.CLEANUP,
            PhysicalItemStatus.ASSEMBLY,
            PhysicalItemStatus.PRIMING,
            PhysicalItemStatus.PAINTING);

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PhysicalItemRepository physicalItemRepository;

    public DashboardService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            PhysicalItemRepository physicalItemRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.physicalItemRepository = physicalItemRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        long totalOrders = orderRepository.count();
        long openOrders = orderRepository.countByStatusIn(OPEN_ORDER_STATUSES);

        long totalItems = physicalItemRepository.count();
        long inProductionItems = physicalItemRepository.countByStatusIn(IN_PRODUCTION_STATUSES);
        long availableItems = physicalItemRepository.countByStatus(PhysicalItemStatus.AVAILABLE);
        long soldItems = physicalItemRepository.countByStatus(PhysicalItemStatus.SOLD);

        BigDecimal totalRevenue = scale(
                orderItemRepository.sumRevenueExcludingStatus(OrderStatus.CANCELLED));
        BigDecimal totalProductionCost = scale(
                orderItemRepository.sumProductionCostExcludingStatus(OrderStatus.CANCELLED));
        BigDecimal grossProfit = totalRevenue.subtract(totalProductionCost);

        List<RecentOrderSummary> recentOrders = orderRepository.findTop5ByOrderByOrderedAtDesc().stream()
                .map(order -> new RecentOrderSummary(
                        order.getId(),
                        order.getOrderNumber(),
                        order.getStatus(),
                        scale(order.getTotalAmount())))
                .toList();

        return new DashboardSummaryResponse(
                totalOrders,
                openOrders,
                totalItems,
                inProductionItems,
                availableItems,
                soldItems,
                totalRevenue,
                totalProductionCost,
                grossProfit,
                recentOrders);
    }

    private static BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
