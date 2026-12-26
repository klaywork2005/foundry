package com.foundry.backend.calculator;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WasteAdjustedMaterialCostCalculatorTest {

    @Test
    void shouldAddConfiguredWastePercentage() {
        MaterialCostCalculator calculator =
                new WasteAdjustedMaterialCostCalculator(new BigDecimal("0.10"));

        BigDecimal result = calculator.calculateMaterialCost(
                new BigDecimal("250"), new BigDecimal("24.00"));

        assertCost("6.60", result);
    }

    @Test
    void shouldMatchStandardCostWhenWasteRateIsZero() {
        MaterialCostCalculator calculator =
                new WasteAdjustedMaterialCostCalculator(BigDecimal.ZERO);

        BigDecimal result = calculator.calculateMaterialCost(
                new BigDecimal("250"), new BigDecimal("24.00"));

        assertCost("6.00", result);
    }

    @Test
    void shouldPreserveFractionsOfACent() {
        MaterialCostCalculator calculator =
                new WasteAdjustedMaterialCostCalculator(new BigDecimal("0.10"));

        BigDecimal result = calculator.calculateMaterialCost(
                new BigDecimal("0.125"), new BigDecimal("20.00"));

        assertCost("0.00275", result);
    }

    @Test
    void shouldRejectNullWasteRate() {
        assertThrows(IllegalArgumentException.class,
                () -> new WasteAdjustedMaterialCostCalculator(null));
    }

    @Test
    void shouldRejectNegativeWasteRate() {
        assertThrows(IllegalArgumentException.class,
                () -> new WasteAdjustedMaterialCostCalculator(new BigDecimal("-0.05")));
    }

    @Test
    void shouldPropagateMaterialValidationErrors() {
        MaterialCostCalculator calculator =
                new WasteAdjustedMaterialCostCalculator(new BigDecimal("0.10"));

        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateMaterialCost(new BigDecimal("-1"), new BigDecimal("24.00")));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateMaterialCost(new BigDecimal("250"), null));
    }

    private static void assertCost(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected cost " + expected + " but got " + actual);
    }
}
