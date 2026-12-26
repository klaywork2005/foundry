package com.foundry.backend.calculator;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class ElectricityCostCalculator {

    private static final BigDecimal WATTS_PER_KILOWATT = BigDecimal.valueOf(1000);

    public BigDecimal calculateElectricityCost(
            BigDecimal powerInWatts,
            BigDecimal durationInHours,
            BigDecimal pricePerKilowattHour) {

        if (powerInWatts == null || powerInWatts.signum() < 0) {
            throw new IllegalArgumentException("Power in watts is required and cannot be negative");
        }
        if (durationInHours == null || durationInHours.signum() < 0) {
            throw new IllegalArgumentException("Duration in hours is required and cannot be negative");
        }
        if (pricePerKilowattHour == null || pricePerKilowattHour.signum() < 0) {
            throw new IllegalArgumentException("Price per kilowatt-hour is required and cannot be negative");
        }

        BigDecimal powerInKilowatts = powerInWatts.divide(WATTS_PER_KILOWATT);
        BigDecimal energyInKilowattHours = powerInKilowatts.multiply(durationInHours);

        return energyInKilowattHours.multiply(pricePerKilowattHour);
    }
}
