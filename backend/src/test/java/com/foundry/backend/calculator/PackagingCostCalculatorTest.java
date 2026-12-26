package com.foundry.backend.calculator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PackagingCostCalculatorTest {

    private final PackagingCostCalculator calculator = new PackagingCostCalculator();

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Standard box,        1.25, 0.40, 0.15, 1.80",
            "All zeros,           0,    0,    0,    0",
            "Sub-cent precision,  0.001, 0.001, 0.002, 0.004"
    })
    void shouldCalculatePackagingCost(String scenario, BigDecimal box, BigDecimal padding, BigDecimal label, BigDecimal expected) {
        BigDecimal actual = calculator.calculatePackagingCost(box, padding, label);
        assertEquals(0, expected.compareTo(actual), () -> scenario + ": expected " + expected + " but got " + actual);
    }

    @Test
    void shouldRejectNullOrNegativeInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePackagingCost(null, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePackagingCost(BigDecimal.ZERO, null, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePackagingCost(BigDecimal.ZERO, BigDecimal.ZERO, null));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePackagingCost(new BigDecimal("-0.01"), BigDecimal.ZERO, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePackagingCost(BigDecimal.ZERO, new BigDecimal("-0.01"), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculatePackagingCost(BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("-0.01")));
    }
}
