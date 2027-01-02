package com.foundry.backend.service;

import com.foundry.backend.dto.OrderDetails;

import com.foundry.backend.dto.CreateOrderRequest;
import com.foundry.backend.dto.OrderResponse;
import com.foundry.backend.entity.Order;
import com.foundry.backend.entity.OrderItem;
import com.foundry.backend.entity.OrderStatus;
import com.foundry.backend.entity.PhysicalItem;
import com.foundry.backend.entity.PhysicalItemStatus;
import com.foundry.backend.repository.OrderRepository;
import com.foundry.backend.repository.PhysicalItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final PhysicalItemRepository physicalItemRepository;

    public OrderService(OrderRepository orderRepository, PhysicalItemRepository physicalItemRepository) {
        this.orderRepository = orderRepository;
        this.physicalItemRepository = physicalItemRepository;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listOrders() {
        return orderRepository.findAll().stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id) {
        return OrderResponse.from(findOrder(id));
    }

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Order request is required");
        }
        String normalizedNumber = request.orderNumber() == null
                ? ""
                : request.orderNumber().trim().toUpperCase();
        if (!normalizedNumber.isEmpty() && orderRepository.existsByOrderNumber(normalizedNumber)) {
            throw new DuplicateResourceException("Order number '" + normalizedNumber + "' already exists");
        }

        Set<Long> seenIds = new HashSet<>();
        for (Long itemId : request.physicalItemIds()) {
            if (itemId == null) {
                throw new IllegalArgumentException("Physical item ID cannot be null");
            }
            if (!seenIds.add(itemId)) {
                throw new IllegalArgumentException("Duplicate physical item ID in order: " + itemId);
            }
        }

        Order order = new Order(request.orderNumber(), request.channel());
        order.recordStatus();
        order.setDetails(request.details());

        for (Long itemId : request.physicalItemIds()) {
            PhysicalItem item = physicalItemRepository.findById(itemId)
                    .orElseThrow(() -> new ResourceNotFoundException("Physical item not found: " + itemId));

            if (item.getStatus() != PhysicalItemStatus.AVAILABLE) {
                throw new InvalidStateTransitionException(
                        "Physical item " + item.getItemCode() + " is not AVAILABLE (current status: "
                                + item.getStatus() + ").");
            }

            item.setStatus(PhysicalItemStatus.RESERVED);
            order.addItem(item, item.getListPrice());
        }

        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long orderId, OrderStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("Order status is required");
        }
        Order order = findOrder(orderId);
        if (!order.canTransitionTo(newStatus)) {
            throw new InvalidStateTransitionException(
                    "Cannot move order " + order.getOrderNumber() + " from " + order.getStatus()
                            + " to " + newStatus + ".");
        }

        order.setStatus(newStatus);
        order.recordStatus();
        if (newStatus == OrderStatus.CANCELLED) {
            for (OrderItem line : order.getItems()) {
                line.getPhysicalItem().setStatus(PhysicalItemStatus.AVAILABLE);
            }
        }
        if (newStatus == OrderStatus.SHIPPED) {
            for (OrderItem line : order.getItems()) {
                line.getPhysicalItem().setStatus(PhysicalItemStatus.SOLD);
            }
        }
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse saveDetails(Long id, OrderDetails details, OrderStatus nextStatus) {
        Order order = findOrder(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new InvalidStateTransitionException("This order has been cancelled.");
        }
        order.setDetails(details);
        if (nextStatus != null) {
            return updateOrderStatus(id, nextStatus);
        }
        return OrderResponse.from(order);
    }

    private Order findOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + id));
    }
}
