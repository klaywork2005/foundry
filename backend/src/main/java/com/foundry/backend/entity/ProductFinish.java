package com.foundry.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "product_finishes")
public class ProductFinish {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @Column(name = "is_handpainted", nullable = false)
    private boolean handpainted;

    @Column(name = "price_surcharge", nullable = false, precision = 10, scale = 2)
    private BigDecimal priceSurcharge;

    protected ProductFinish() {
        // Required by JPA
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public boolean isHandpainted() {
        return handpainted;
    }

    public BigDecimal getPriceSurcharge() {
        return priceSurcharge;
    }
}
