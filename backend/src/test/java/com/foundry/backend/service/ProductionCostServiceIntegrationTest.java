package com.foundry.backend.service;

import com.foundry.backend.calculator.MaterialCostCalculator;
import com.foundry.backend.calculator.StandardMaterialCostCalculator;
import com.foundry.backend.calculator.WasteAdjustedMaterialCostCalculator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

@SpringBootTest
class ProductionCostServiceIntegrationTest {

    @Autowired
    @Qualifier("wasteAdjustedMaterialCostCalculator")
    private MaterialCostCalculator qualifiedWasteCalculator;

    @Test
    void shouldWireAllCalculatorsIntoTheSingletonService(ApplicationContext context) {
        ProductionCostService service = context.getBean(ProductionCostService.class);
        assertSame(service, context.getBean(ProductionCostService.class));

        ProductionCostInput input = new ProductionCostInput(
                new BigDecimal("250"), new BigDecimal("24.00"),
                new BigDecimal("200"), new BigDecimal("5"), new BigDecimal("0.15"),
                new BigDecimal("0.5"), new BigDecimal("20.00"),
                new BigDecimal("50"), new BigDecimal("40.00"),
                new BigDecimal("1.25"), new BigDecimal("0.40"), new BigDecimal("0.15"));

        assertEquals(new BigDecimal("19.95"), service.calculateProductionCost(input));
    }

    @Test
    void shouldRegisterBothMaterialCalculatorsWithStandardAsPrimary(ApplicationContext context) {
        Set<String> beanNames = Set.of(context.getBeanNamesForType(MaterialCostCalculator.class));
        assertEquals(
                Set.of("standardMaterialCostCalculator", "wasteAdjustedMaterialCostCalculator"),
                beanNames);

        MaterialCostCalculator primary = context.getBean(MaterialCostCalculator.class);
        assertInstanceOf(StandardMaterialCostCalculator.class, primary);
        assertSame(primary, context.getBean("standardMaterialCostCalculator", MaterialCostCalculator.class));
    }

    @Test
    void shouldInjectWasteAdjustedCalculatorWhenQualified(ApplicationContext context) {
        assertInstanceOf(WasteAdjustedMaterialCostCalculator.class, qualifiedWasteCalculator);
        assertSame(
                qualifiedWasteCalculator,
                context.getBean("wasteAdjustedMaterialCostCalculator", MaterialCostCalculator.class));

        BigDecimal wasteCost = qualifiedWasteCalculator.calculateMaterialCost(
                new BigDecimal("250"), new BigDecimal("24.00"));
        assertEquals(0, new BigDecimal("6.60").compareTo(wasteCost));
    }
}
