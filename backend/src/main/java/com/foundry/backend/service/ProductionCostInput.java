package com.foundry.backend.service;

import java.math.BigDecimal;

public record ProductionCostInput(
        BigDecimal weightInGrams,
        BigDecimal pricePerKilogram,
        BigDecimal powerInWatts,
        BigDecimal durationInHours,
        BigDecimal pricePerKilowattHour,
        BigDecimal laborHours,
        BigDecimal laborHourlyRate,
        BigDecimal paintVolumeInMilliliters,
        BigDecimal paintPricePerLiter,
        BigDecimal boxCost,
        BigDecimal paddingCost,
        BigDecimal labelCost
) {
}
