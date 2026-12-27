package com.foundry.backend.service;

import com.foundry.backend.dto.DashboardSummaryResponse;
import com.foundry.backend.entity.Order;
import com.foundry.backend.entity.OrderStatus;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.repository.OrderItemRepository;
import com.foundry.backend.repository.OrderRepository;
import com.foundry.backend.repository.PhysicalItemRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardServiceTest {

    @Test
    void shouldAggregateOrderInventoryAndProfitMetrics() {
        OrderRepository orderRepository = mock(OrderRepository.class);
        OrderItemRepository orderItemRepository = mock(OrderItemRepository.class);
        PhysicalItemRepository physicalItemRepository = mock(PhysicalItemRepository.class);

        when(orderRepository.count()).thenReturn(4L);
        when(orderRepository.countByStatusIn(anyCollection())).thenReturn(2L);
        when(physicalItemRepository.count()).thenReturn(10L);
        when(physicalItemRepository.countByStatusIn(anyCollection())).thenReturn(3L);
        when(physicalItemRepository.countByStatus(PhysicalItemStatus.AVAILABLE)).thenReturn(5L);
        when(physicalItemRepository.countByStatus(PhysicalItemStatus.SOLD)).thenReturn(2L);
        when(orderItemRepository.sumRevenueExcludingStatus(OrderStatus.CANCELLED))
                .thenReturn(new BigDecimal("180.00"));
        when(orderItemRepository.sumProductionCostExcludingStatus(OrderStatus.CANCELLED))
                .thenReturn(new BigDecimal("54.75"));

        Order recent = new Order("ORD-1048", "ETSY");
        when(orderRepository.findTop5ByOrderByOrderedAtDesc()).thenReturn(List.of(recent));

        DashboardService service = new DashboardService(
                orderRepository, orderItemRepository, physicalItemRepository);
        DashboardSummaryResponse summary = service.getSummary();

        assertEquals(4L, summary.totalOrders());
        assertEquals(2L, summary.openOrders());
        assertEquals(3L, summary.inProductionItems());
        assertEquals(5L, summary.availableItems());
        assertEquals(new BigDecimal("180.00"), summary.totalRevenue());
        assertEquals(new BigDecimal("54.75"), summary.totalProductionCost());
        assertEquals(new BigDecimal("125.25"), summary.grossProfit());
        assertEquals(1, summary.recentOrders().size());
        assertEquals("ORD-1048", summary.recentOrders().get(0).orderNumber());
    }
}
