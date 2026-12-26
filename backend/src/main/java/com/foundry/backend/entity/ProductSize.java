package com.foundry.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "product_sizes")
public class ProductSize {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "size_inches", nullable = false, unique = true)
    private Integer sizeInches;

    @Column(name = "base_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal basePrice;

    protected ProductSize() {
        // Required by JPA
    }

    public Long getId() {
        return id;
    }

    public Integer getSizeInches() {
        return sizeInches;
    }

    public BigDecimal getBasePrice() {
        return basePrice;
    }
}
