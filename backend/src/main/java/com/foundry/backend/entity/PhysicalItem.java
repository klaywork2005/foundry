package com.foundry.backend.entity;

import jakarta.persistence.Version;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Entity
@Table(name = "physical_items")
public class PhysicalItem {

    @Version
    private long version;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "design_id", nullable = false)
    private ProductDesign design;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "size_id", nullable = false)
    private ProductSize size;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "finish_id", nullable = false)
    private ProductFinish finish;

    @Column(name = "item_code", nullable = false, unique = true, length = 40)
    private String itemCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PhysicalItemStatus status = PhysicalItemStatus.PRINTING;

    @Column(name = "production_cost", precision = 10, scale = 2)
    private BigDecimal productionCost;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PhysicalItem() {
        // Required by JPA
    }

    public PhysicalItem(
            ProductDesign design,
            ProductSize size,
            ProductFinish finish,
            String itemCode,
            BigDecimal productionCost) {
        if (design == null || size == null || finish == null) {
            throw new IllegalArgumentException("Design, size, and finish are required");
        }
        if (itemCode == null || itemCode.isBlank()) {
            throw new IllegalArgumentException("Item code is required");
        }
        if (productionCost != null && productionCost.signum() < 0) {
            throw new IllegalArgumentException("Production cost cannot be negative");
        }
        this.design = design;
        this.size = size;
        this.finish = finish;
        this.itemCode = itemCode.trim().toUpperCase();
        this.status = PhysicalItemStatus.PRINTING;
        this.productionCost = productionCost;
    }

    public BigDecimal getListPrice() {
        return size.getBasePrice().add(finish.getPriceSurcharge());
    }

    public Optional<PhysicalItemStatus> nextAllowedStatus() {
        return switch (status) {
            case PRINTING -> Optional.of(PhysicalItemStatus.CLEANUP);
            case CLEANUP -> Optional.of(PhysicalItemStatus.ASSEMBLY);
            case ASSEMBLY -> Optional.of(
                    finish.isHandpainted() ? PhysicalItemStatus.PRIMING : PhysicalItemStatus.AVAILABLE);
            case PRIMING -> Optional.of(PhysicalItemStatus.PAINTING);
            case PAINTING -> Optional.of(PhysicalItemStatus.AVAILABLE);
            case AVAILABLE -> Optional.of(PhysicalItemStatus.RESERVED);
            case RESERVED -> Optional.of(PhysicalItemStatus.SOLD);
            case SOLD -> Optional.empty();
        };
    }

    public boolean canTransitionTo(PhysicalItemStatus target) {
        return target != null && nextAllowedStatus().filter(target::equals).isPresent();
    }

    public Long getId() {
        return id;
    }

    public ProductDesign getDesign() {
        return design;
    }

    public ProductSize getSize() {
        return size;
    }

    public ProductFinish getFinish() {
        return finish;
    }

    public String getItemCode() {
        return itemCode;
    }

    public PhysicalItemStatus getStatus() {
        return status;
    }

    public void setStatus(PhysicalItemStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Status is required");
        }
        this.status = status;
    }

    public BigDecimal getProductionCost() {
        return productionCost;
    }

    public void setProductionCost(BigDecimal productionCost) {
        if (productionCost != null && productionCost.signum() < 0) {
            throw new IllegalArgumentException("Production cost cannot be negative");
        }
        this.productionCost = productionCost;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
