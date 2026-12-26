package com.foundry.backend.calculator;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MaterialCostCalculatorTest {

    private final MaterialCostCalculator calculator = new StandardMaterialCostCalculator();

    @Test
    void shouldCalculateMaterialCost() {
        BigDecimal weight = new BigDecimal("250");
        BigDecimal price = new BigDecimal("24.00");

        BigDecimal result = calculator.calculateMaterialCost(weight, price);

        assertCost("6.00", result);
    }

    @Test
    void shouldCalculateOneKilogram() {
        assertCost("20.00", calculator.calculateMaterialCost(
                new BigDecimal("1000"), new BigDecimal("20.00")));
    }

    @Test
    void shouldHandleFractionalWeight() {
        assertCost("0.25", calculator.calculateMaterialCost(
                new BigDecimal("12.5"), new BigDecimal("20.00")));
    }

    @Test
    void shouldPreserveFractionsOfACent() {
        assertCost("0.0025", calculator.calculateMaterialCost(
                new BigDecimal("0.125"), new BigDecimal("20.00")));
    }

    @Test
    void shouldReturnZeroForZeroWeight() {
        assertCost("0", calculator.calculateMaterialCost(BigDecimal.ZERO, new BigDecimal("24.00")));
    }

    @Test
    void shouldReturnZeroForZeroPrice() {
        assertCost("0", calculator.calculateMaterialCost(new BigDecimal("250"), BigDecimal.ZERO));
    }

    @Test
    void shouldRejectNegativeWeight() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateMaterialCost(new BigDecimal("-0.1"), BigDecimal.ONE));
    }

    @Test
    void shouldRejectNegativePrice() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateMaterialCost(BigDecimal.ONE, new BigDecimal("-0.01")));
    }

    @Test
    void shouldRejectNullWeight() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateMaterialCost(null, BigDecimal.ONE));
    }

    @Test
    void shouldRejectNullPrice() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateMaterialCost(BigDecimal.ONE, null));
    }

    private static void assertCost(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Expected cost " + expected + " but got " + actual);
    }
}
