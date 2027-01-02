package com.foundry.backend.entity;

import com.foundry.backend.dto.OrderDetails;
import jakarta.persistence.Convert;
import jakarta.persistence.Version;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Version
    private long version;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 40)
    private String orderNumber;

    @Column(nullable = false, length = 30)
    private String channel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.NEW;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = OrderDetailsConverter.class)
    private OrderDetails details;

    @Column(columnDefinition = "TEXT")
    private String history;

    public OrderDetails getDetails() { return details; }
    public void setDetails(OrderDetails details) { this.details = details; }
    public String getHistory() { return history; }

    public void recordStatus() {
        String entry = LocalDateTime.now().withNano(0) + " " + status;
        history = history == null ? entry : history + "\n" + entry;
    }

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);

    @Column(name = "ordered_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime orderedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
        // Required by JPA
    }

    public Order(String orderNumber, String channel) {
        if (orderNumber == null || orderNumber.isBlank()) {
            throw new IllegalArgumentException("Order number is required");
        }
        if (channel == null || channel.isBlank()) {
            throw new IllegalArgumentException("Channel is required");
        }
        this.orderNumber = orderNumber.trim().toUpperCase();
        this.channel = channel.trim().toUpperCase();
        this.status = OrderStatus.NEW;
        this.totalAmount = BigDecimal.ZERO.setScale(2);
    }

    public void addItem(PhysicalItem physicalItem, BigDecimal unitPrice) {
        if (physicalItem == null) {
            throw new IllegalArgumentException("Physical item is required");
        }
        if (unitPrice == null || unitPrice.signum() < 0) {
            throw new IllegalArgumentException("Unit price is required and cannot be negative");
        }
        OrderItem line = new OrderItem(this, physicalItem, unitPrice);
        items.add(line);
        totalAmount = totalAmount.add(unitPrice);
    }

    public boolean canTransitionTo(OrderStatus target) {
        if (target == null) {
            return false;
        }
        return switch (status) {
            case NEW -> target == OrderStatus.IN_PROGRESS || target == OrderStatus.CANCELLED;
            case IN_PROGRESS -> target == OrderStatus.READY_TO_SHIP || target == OrderStatus.CANCELLED;
            case READY_TO_SHIP -> target == OrderStatus.SHIPPED || target == OrderStatus.CANCELLED;
            case SHIPPED, CANCELLED -> false;
        };
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getChannel() {
        return channel;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Status is required");
        }
        this.status = status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDateTime getOrderedAt() {
        return orderedAt;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
