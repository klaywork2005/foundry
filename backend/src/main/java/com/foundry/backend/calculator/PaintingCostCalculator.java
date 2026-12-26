package com.foundry.backend.calculator;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class PaintingCostCalculator {

    private static final BigDecimal MILLILITERS_PER_LITER = BigDecimal.valueOf(1000);

    public BigDecimal calculatePaintingCost(
            BigDecimal paintVolumeInMilliliters,
            BigDecimal pricePerLiter) {
        if (paintVolumeInMilliliters == null || paintVolumeInMilliliters.signum() < 0) {
            throw new IllegalArgumentException("Paint volume in milliliters is required and cannot be negative");
        }
        if (pricePerLiter == null || pricePerLiter.signum() < 0) {
            throw new IllegalArgumentException("Price per liter is required and cannot be negative");
        }

        BigDecimal volumeInLiters = paintVolumeInMilliliters.divide(MILLILITERS_PER_LITER);
        return volumeInLiters.multiply(pricePerLiter);
    }
}
