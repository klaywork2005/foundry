package com.foundry.backend.dto;

import com.foundry.backend.service.ProductionCostInput;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CalculateItemCostRequest(
        @NotNull(message = "Weight in grams is required")
        @DecimalMin(value = "0.00", message = "Weight in grams cannot be negative")
        BigDecimal weightInGrams,

        @NotNull(message = "Price per kilogram is required")
        @DecimalMin(value = "0.00", message = "Price per kilogram cannot be negative")
        BigDecimal pricePerKilogram,

        @NotNull(message = "Power in watts is required")
        @DecimalMin(value = "0.00", message = "Power in watts cannot be negative")
        BigDecimal powerInWatts,

        @NotNull(message = "Duration in hours is required")
        @DecimalMin(value = "0.00", message = "Duration in hours cannot be negative")
        BigDecimal durationInHours,

        @NotNull(message = "Price per kilowatt-hour is required")
        @DecimalMin(value = "0.00", message = "Price per kilowatt-hour cannot be negative")
        BigDecimal pricePerKilowattHour,

        @NotNull(message = "Labor hours are required")
        @DecimalMin(value = "0.00", message = "Labor hours cannot be negative")
        BigDecimal laborHours,

        @NotNull(message = "Labor hourly rate is required")
        @DecimalMin(value = "0.00", message = "Labor hourly rate cannot be negative")
        BigDecimal laborHourlyRate,

        @NotNull(message = "Paint volume in milliliters is required")
        @DecimalMin(value = "0.00", message = "Paint volume cannot be negative")
        BigDecimal paintVolumeInMilliliters,

        @NotNull(message = "Paint price per liter is required")
        @DecimalMin(value = "0.00", message = "Paint price per liter cannot be negative")
        BigDecimal paintPricePerLiter,

        @NotNull(message = "Box cost is required")
        @DecimalMin(value = "0.00", message = "Box cost cannot be negative")
        BigDecimal boxCost,

        @NotNull(message = "Padding cost is required")
        @DecimalMin(value = "0.00", message = "Padding cost cannot be negative")
        BigDecimal paddingCost,

        @NotNull(message = "Label cost is required")
        @DecimalMin(value = "0.00", message = "Label cost cannot be negative")
        BigDecimal labelCost
) {
    public ProductionCostInput toProductionCostInput() {
        return new ProductionCostInput(
                weightInGrams,
                pricePerKilogram,
                powerInWatts,
                durationInHours,
                pricePerKilowattHour,
                laborHours,
                laborHourlyRate,
                paintVolumeInMilliliters,
                paintPricePerLiter,
                boxCost,
                paddingCost,
                labelCost);
    }
}
