package com.foundry.backend.calculator;

import java.math.BigDecimal;

public interface MaterialCostCalculator {

    BigDecimal calculateMaterialCost(BigDecimal weightInGrams, BigDecimal pricePerKilogram);
}
