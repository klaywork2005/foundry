package com.foundry.backend.config;

import com.foundry.backend.calculator.MaterialCostCalculator;
import com.foundry.backend.calculator.StandardMaterialCostCalculator;
import com.foundry.backend.calculator.WasteAdjustedMaterialCostCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.math.BigDecimal;

@Configuration
public class CalculatorConfig {

    private static final BigDecimal DEFAULT_WASTE_RATE = new BigDecimal("0.10");

    @Bean
    @Primary
    public MaterialCostCalculator standardMaterialCostCalculator() {
        return new StandardMaterialCostCalculator();
    }

    @Bean
    public MaterialCostCalculator wasteAdjustedMaterialCostCalculator() {
        return new WasteAdjustedMaterialCostCalculator(DEFAULT_WASTE_RATE);
    }
}
