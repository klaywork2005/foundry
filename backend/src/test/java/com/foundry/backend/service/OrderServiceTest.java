package com.foundry.backend.service;

import com.foundry.backend.dto.CreateOrderRequest;
import com.foundry.backend.dto.OrderResponse;
import com.foundry.backend.entity.Order;
import com.foundry.backend.entity.OrderStatus;
import com.foundry.backend.entity.PhysicalItem;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.entity.ProductDesign;
import com.foundry.backend.entity.ProductFinish;
import com.foundry.backend.entity.ProductSize;
import com.foundry.backend.repository.OrderRepository;
import com.foundry.backend.repository.PhysicalItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderServiceTest {

    private OrderRepository orderRepository;
    private PhysicalItemRepository physicalItemRepository;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        physicalItemRepository = mock(PhysicalItemRepository.class);
        orderService = new OrderService(orderRepository, physicalItemRepository);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void shouldReserveItemsSnapshotPricesAndTotalOrder() {
        PhysicalItem dragon = availableItem("DRG-10-BRZ-0001", "50.00", "10.00", true);
        PhysicalItem vase = availableItem("VSE-06-WHT-0001", "30.00", "0.00", false);

        when(orderRepository.existsByOrderNumber("ORD-1001")).thenReturn(false);
        when(physicalItemRepository.findById(1L)).thenReturn(Optional.of(dragon));
        when(physicalItemRepository.findById(2L)).thenReturn(Optional.of(vase));

        OrderResponse response = orderService.createOrder(
                new CreateOrderRequest("ord-1001", "etsy", List.of(1L, 2L)));

        assertEquals("ORD-1001", response.orderNumber());
        assertEquals("ETSY", response.channel());
        assertEquals(OrderStatus.NEW, response.status());
        assertEquals(0, new BigDecimal("90.00").compareTo(response.totalAmount()));
        assertEquals(PhysicalItemStatus.RESERVED, dragon.getStatus());
        assertEquals(PhysicalItemStatus.RESERVED, vase.getStatus());
    }

    @Test
    void shouldRejectNonAvailableItem() {
        PhysicalItem printing = availableItem("DRG-10-BRZ-0002", "50.00", "10.00", true);
        printing.setStatus(PhysicalItemStatus.PRINTING);

        when(orderRepository.existsByOrderNumber("ORD-1002")).thenReturn(false);
        when(physicalItemRepository.findById(1L)).thenReturn(Optional.of(printing));

        assertThrows(InvalidStateTransitionException.class, () ->
                orderService.createOrder(new CreateOrderRequest("ORD-1002", "DIRECT", List.of(1L))));
    }

    @Test
    void shouldRejectDuplicateItemIdsInSameOrder() {
        when(orderRepository.existsByOrderNumber("ORD-1003")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () ->
                orderService.createOrder(new CreateOrderRequest("ORD-1003", "DIRECT", List.of(1L, 1L))));
    }

    @Test
    void shouldMarkReservedItemsSoldWhenOrderShips() {
        PhysicalItem item = availableItem("DRG-10-BRZ-0001", "50.00", "10.00", true);
        item.setStatus(PhysicalItemStatus.RESERVED);

        Order order = new Order("ORD-1004", "DIRECT");
        order.addItem(item, new BigDecimal("60.00"));
        order.setStatus(OrderStatus.READY_TO_SHIP);

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        OrderResponse response = orderService.updateOrderStatus(1L, OrderStatus.SHIPPED);

        assertEquals(OrderStatus.SHIPPED, response.status());
        assertEquals(PhysicalItemStatus.SOLD, item.getStatus());
    }

    @Test
    void shouldRejectInvalidOrderStatusJump() {
        Order order = new Order("ORD-1005", "DIRECT");
        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

        assertThrows(InvalidStateTransitionException.class, () ->
                orderService.updateOrderStatus(1L, OrderStatus.SHIPPED));
    }

    private static PhysicalItem availableItem(
            String code, String basePrice, String surcharge, boolean handpainted) {
        ProductDesign design = new ProductDesign("DRG", "Articulated Dragon", null);
        ProductSize size = mock(ProductSize.class);
        when(size.getSizeInches()).thenReturn(10);
        when(size.getBasePrice()).thenReturn(new BigDecimal(basePrice));

        ProductFinish finish = mock(ProductFinish.class);
        when(finish.getCode()).thenReturn(handpainted ? "BRZ" : "WHT");
        when(finish.getName()).thenReturn(handpainted ? "Handpainted Bronze" : "White");
        when(finish.isHandpainted()).thenReturn(handpainted);
        when(finish.getPriceSurcharge()).thenReturn(new BigDecimal(surcharge));

        PhysicalItem item = new PhysicalItem(design, size, finish, code, new BigDecimal("19.95"));
        item.setStatus(PhysicalItemStatus.AVAILABLE);
        return item;
    }
}
