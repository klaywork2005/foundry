package com.foundry.backend.calculator;

import java.math.BigDecimal;

public class WasteAdjustedMaterialCostCalculator implements MaterialCostCalculator {

    private final MaterialCostCalculator baseCalculator = new StandardMaterialCostCalculator();
    private final BigDecimal wasteMultiplier;

    public WasteAdjustedMaterialCostCalculator(BigDecimal wasteRate) {
        if (wasteRate == null || wasteRate.signum() < 0) {
            throw new IllegalArgumentException("Waste rate is required and cannot be negative");
        }
        this.wasteMultiplier = BigDecimal.ONE.add(wasteRate);
    }

    @Override
    public BigDecimal calculateMaterialCost(
            BigDecimal weightInGrams,
            BigDecimal pricePerKilogram) {
        BigDecimal baseCost = baseCalculator.calculateMaterialCost(weightInGrams, pricePerKilogram);
        return baseCost.multiply(wasteMultiplier);
    }
}
