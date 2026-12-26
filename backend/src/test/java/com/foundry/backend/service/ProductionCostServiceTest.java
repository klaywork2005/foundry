package com.foundry.backend.service;

import com.foundry.backend.calculator.ElectricityCostCalculator;
import com.foundry.backend.calculator.LaborCostCalculator;
import com.foundry.backend.calculator.PackagingCostCalculator;
import com.foundry.backend.calculator.PaintingCostCalculator;
import com.foundry.backend.calculator.StandardMaterialCostCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductionCostServiceTest {

    private ProductionCostService service;

    @BeforeEach
    void setUp() {
        service = new ProductionCostService(
                new StandardMaterialCostCalculator(),
                new ElectricityCostCalculator(),
                new LaborCostCalculator(),
                new PaintingCostCalculator(),
                new PackagingCostCalculator());
    }

    @Test
    void shouldCombineAllCostComponentsAndRoundFinalTotal() {
        ProductionCostInput input = new ProductionCostInput(
                new BigDecimal("250"), new BigDecimal("24.00"),          // material: 6.00
                new BigDecimal("200"), new BigDecimal("5"), new BigDecimal("0.15"), // electricity: 0.15
                new BigDecimal("0.5"), new BigDecimal("20.00"),          // labor: 10.00
                new BigDecimal("50"), new BigDecimal("40.00"),           // painting: 2.00
                new BigDecimal("1.25"), new BigDecimal("0.40"), new BigDecimal("0.15") // packaging: 1.80
        );

        assertEquals(new BigDecimal("19.95"), service.calculateProductionCost(input));
    }

    @Test
    void shouldRoundOnlyOnceAfterSummingAllComponents() {
        // 0.004 (labor) + 0.004 (painting) + 0.004 (packaging) = 0.012 -> rounds to 0.01
        // Rounding each component individually would give 0.00.
        ProductionCostInput input = new ProductionCostInput(
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("0.001"), new BigDecimal("4.00"),
                new BigDecimal("0.1"), new BigDecimal("40.00"),
                new BigDecimal("0.001"), new BigDecimal("0.001"), new BigDecimal("0.002")
        );

        assertEquals(new BigDecimal("0.01"), service.calculateProductionCost(input));
    }

    @Test
    void shouldReturnZeroWhenAllInputsAreZero() {
        ProductionCostInput input = new ProductionCostInput(
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        );

        assertEquals(new BigDecimal("0.00"), service.calculateProductionCost(input));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "Standard print,           250, 24, 200, 5,   0.15, 6.15",
            "Electricity only,           0, 24, 200, 5,   0.15, 0.15",
            "Material only,            250, 24,   0, 5,   0.15, 6.00",
            "Fractional print hours,   250, 24, 250, 2.5, 0.16, 6.10",
            "Round half up after sum, 0.125, 20, 25, 1,   0.10, 0.01"
    })
    void shouldCalculateMaterialAndElectricityWhenOtherCostsAreZero(
            String scenario, BigDecimal grams, BigDecimal price,
            BigDecimal watts, BigDecimal hours, BigDecimal rate, BigDecimal expected) {
        ProductionCostInput input = new ProductionCostInput(
                grams, price,
                watts, hours, rate,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO
        );

        assertEquals(expected, service.calculateProductionCost(input), scenario);
    }

    @Test
    void shouldRejectNullInput() {
        assertThrows(IllegalArgumentException.class, () -> service.calculateProductionCost(null));
    }

    @Test
    void shouldPropagateValidationErrorsFromAnyCalculator() {
        ProductionCostInput negativeMaterial = new ProductionCostInput(
                new BigDecimal("-1"), BigDecimal.ONE,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        ProductionCostInput negativeLabor = new ProductionCostInput(
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("-0.5"), BigDecimal.TEN,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        ProductionCostInput missingBox = new ProductionCostInput(
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO,
                null, BigDecimal.ZERO, BigDecimal.ZERO);

        assertThrows(IllegalArgumentException.class, () -> service.calculateProductionCost(negativeMaterial));
        assertThrows(IllegalArgumentException.class, () -> service.calculateProductionCost(negativeLabor));
        assertThrows(IllegalArgumentException.class, () -> service.calculateProductionCost(missingBox));
    }
}
