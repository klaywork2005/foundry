package com.foundry.backend.calculator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LaborCostCalculatorTest {

    private final LaborCostCalculator calculator = new LaborCostCalculator();

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Standard labor,      0.5,   20.00, 10.00",
            "Fractional hours,    0.25,  22.50,  5.625",
            "Zero hours,          0,     20.00,  0",
            "Zero hourly rate,    1.5,    0,     0",
            "Sub-cent precision,  0.001,  4.00,  0.004"
    })
    void shouldCalculateLaborCost(String scenario, BigDecimal hours, BigDecimal rate, BigDecimal expected) {
        BigDecimal actual = calculator.calculateLaborCost(hours, rate);
        assertEquals(0, expected.compareTo(actual), () -> scenario + ": expected " + expected + " but got " + actual);
    }

    @Test
    void shouldRejectNullOrNegativeInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateLaborCost(null, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateLaborCost(BigDecimal.ONE, null));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateLaborCost(new BigDecimal("-0.1"), BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateLaborCost(BigDecimal.ONE, new BigDecimal("-0.01")));
    }
}
