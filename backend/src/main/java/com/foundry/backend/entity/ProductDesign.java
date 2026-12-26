package com.foundry.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "product_designs")
public class ProductDesign {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sku_prefix", nullable = false, unique = true, length = 20)
    private String skuPrefix;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    protected ProductDesign() {
        // Required by JPA
    }

    public ProductDesign(String skuPrefix, String name, String description) {
        if (skuPrefix == null || skuPrefix.isBlank()) {
            throw new IllegalArgumentException("SKU prefix is required");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Design name is required");
        }
        this.skuPrefix = skuPrefix.trim().toUpperCase();
        this.name = name.trim();
        this.description = description;
        this.active = true;
    }

    public Long getId() {
        return id;
    }

    public String getSkuPrefix() {
        return skuPrefix;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Design name is required");
        }
        this.name = name.trim();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
