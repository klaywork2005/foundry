package com.foundry.backend.service;

import com.foundry.backend.calculator.ElectricityCostCalculator;
import com.foundry.backend.calculator.LaborCostCalculator;
import com.foundry.backend.calculator.MaterialCostCalculator;
import com.foundry.backend.calculator.PackagingCostCalculator;
import com.foundry.backend.calculator.PaintingCostCalculator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class ProductionCostService {

    private final MaterialCostCalculator materialCostCalculator;
    private final ElectricityCostCalculator electricityCostCalculator;
    private final LaborCostCalculator laborCostCalculator;
    private final PaintingCostCalculator paintingCostCalculator;
    private final PackagingCostCalculator packagingCostCalculator;

    public ProductionCostService(
            MaterialCostCalculator materialCostCalculator,
            ElectricityCostCalculator electricityCostCalculator,
            LaborCostCalculator laborCostCalculator,
            PaintingCostCalculator paintingCostCalculator,
            PackagingCostCalculator packagingCostCalculator) {
        this.materialCostCalculator = materialCostCalculator;
        this.electricityCostCalculator = electricityCostCalculator;
        this.laborCostCalculator = laborCostCalculator;
        this.paintingCostCalculator = paintingCostCalculator;
        this.packagingCostCalculator = packagingCostCalculator;
    }

    public BigDecimal calculateProductionCost(ProductionCostInput input) {
        if (input == null) {
            throw new IllegalArgumentException("Production cost input is required");
        }

        BigDecimal materialCost = materialCostCalculator.calculateMaterialCost(
                input.weightInGrams(), input.pricePerKilogram());
        BigDecimal electricityCost = electricityCostCalculator.calculateElectricityCost(
                input.powerInWatts(), input.durationInHours(), input.pricePerKilowattHour());
        BigDecimal laborCost = laborCostCalculator.calculateLaborCost(
                input.laborHours(), input.laborHourlyRate());
        BigDecimal paintingCost = paintingCostCalculator.calculatePaintingCost(
                input.paintVolumeInMilliliters(), input.paintPricePerLiter());
        BigDecimal packagingCost = packagingCostCalculator.calculatePackagingCost(
                input.boxCost(), input.paddingCost(), input.labelCost());

        return materialCost
                .add(electricityCost)
                .add(laborCost)
                .add(paintingCost)
                .add(packagingCost)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
