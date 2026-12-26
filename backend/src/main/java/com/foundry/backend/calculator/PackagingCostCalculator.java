package com.foundry.backend.calculator;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class PackagingCostCalculator {

    public BigDecimal calculatePackagingCost(
            BigDecimal boxCost,
            BigDecimal paddingCost,
            BigDecimal labelCost) {
        if (boxCost == null || boxCost.signum() < 0) {
            throw new IllegalArgumentException("Box cost is required and cannot be negative");
        }
        if (paddingCost == null || paddingCost.signum() < 0) {
            throw new IllegalArgumentException("Padding cost is required and cannot be negative");
        }
        if (labelCost == null || labelCost.signum() < 0) {
            throw new IllegalArgumentException("Label cost is required and cannot be negative");
        }

        return boxCost.add(paddingCost).add(labelCost);
    }
}
