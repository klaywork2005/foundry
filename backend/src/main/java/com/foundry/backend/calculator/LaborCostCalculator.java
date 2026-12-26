package com.foundry.backend.calculator;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class LaborCostCalculator {

    public BigDecimal calculateLaborCost(BigDecimal durationInHours, BigDecimal hourlyRate) {
        if (durationInHours == null || durationInHours.signum() < 0) {
            throw new IllegalArgumentException("Duration in hours is required and cannot be negative");
        }
        if (hourlyRate == null || hourlyRate.signum() < 0) {
            throw new IllegalArgumentException("Hourly rate is required and cannot be negative");
        }

        return durationInHours.multiply(hourlyRate);
    }
}
