package com.foundry.backend.calculator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaintingCostCalculatorTest {

    private final PaintingCostCalculator calculator = new PaintingCostCalculator();

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Standard coat,       50,   40.00, 2.00",
            "One full liter,    1000,   35.00, 35.00",
            "Zero volume,          0,   40.00, 0",
            "Zero price,          50,    0,    0",
            "Sub-cent precision,   0.1, 40.00, 0.004"
    })
    void shouldCalculatePaintingCost(String scenario, BigDecimal ml, BigDecimal pricePerLiter, BigDecimal expected) {
        BigDecimal actual = calculator.calculatePaintingCost(ml, pricePerLiter);
        assertEquals(0, expected.compareTo(actual), () -> scenario + ": expected " + expected + " but got " + actual);
    }

    @Test
    void shouldRejectNullOrNegativeInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePaintingCost(null, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePaintingCost(BigDecimal.ONE, null));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePaintingCost(new BigDecimal("-1"), BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePaintingCost(BigDecimal.ONE, new BigDecimal("-0.01")));
    }
}
