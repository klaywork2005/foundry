package com.foundry.backend.calculator;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ElectricityCostCalculatorTest {

    private final ElectricityCostCalculator calculator = new ElectricityCostCalculator();

    @ParameterizedTest(name = "{0} W for {1} hours at {2} per kWh costs {3}")
    @CsvSource({
            "200,  5,   0.15, 0.15",
            "1000, 1,   0.20, 0.20",
            "150,  8,   0.12, 0.144",
            "250,  2.5, 0.16, 0.10",
            "500,  0,   0.15, 0",
            "0,    10,  0.15, 0",
            "200,  5,   0,    0"
    })
    void shouldCalculateElectricityCost(
            BigDecimal watts, BigDecimal hours, BigDecimal rate, BigDecimal expected) {
        BigDecimal actual = calculator.calculateElectricityCost(watts, hours, rate);

        assertEquals(0, expected.compareTo(actual),
                () -> "Expected cost " + expected + " but got " + actual);
    }

    @ParameterizedTest(name = "Rejects watts={0}, hours={1}, rate={2}")
    @CsvSource(value = {
            "-200, 5,    0.15",
            "200,  -5,   0.15",
            "200,  5,   -0.15",
            "null, 5,    0.15",
            "200,  null, 0.15",
            "200,  5,    null"
    }, nullValues = "null")
    void shouldRejectInvalidInputs(BigDecimal watts, BigDecimal hours, BigDecimal rate) {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateElectricityCost(watts, hours, rate));
    }
}
