package com.foundry.backend.calculator;

import java.math.BigDecimal;

public class StandardMaterialCostCalculator implements MaterialCostCalculator {

    private static final BigDecimal GRAMS_PER_KILOGRAM = BigDecimal.valueOf(1000);

    @Override
    public BigDecimal calculateMaterialCost(
            BigDecimal weightInGrams,
            BigDecimal pricePerKilogram) {
        if (weightInGrams == null || weightInGrams.signum() < 0) {
            throw new IllegalArgumentException("Weight in grams is required and cannot be negative");
        }
        if (pricePerKilogram == null || pricePerKilogram.signum() < 0) {
            throw new IllegalArgumentException("Price per kilogram is required and cannot be negative");
        }

        return gramsToKilograms(weightInGrams).multiply(pricePerKilogram);
    }

    private BigDecimal gramsToKilograms(BigDecimal grams) {
        return grams.divide(GRAMS_PER_KILOGRAM);
    }
}
