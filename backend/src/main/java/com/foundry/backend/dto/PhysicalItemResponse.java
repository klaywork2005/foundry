package com.foundry.backend.dto;

import com.foundry.backend.entity.PhysicalItem;
import com.foundry.backend.entity.PhysicalItemStatus;

import java.math.BigDecimal;

public record PhysicalItemResponse(
        Long id,
        Long designId,
        String designName,
        Integer sizeInches,
        String finishCode,
        String finishName,
        boolean handpainted,
        String itemCode,
        PhysicalItemStatus status,
        BigDecimal productionCost,
        BigDecimal listPrice
) {
    public static PhysicalItemResponse from(PhysicalItem item) {
        return new PhysicalItemResponse(
                item.getId(),
                item.getDesign().getId(),
                item.getDesign().getName(),
                item.getSize().getSizeInches(),
                item.getFinish().getCode(),
                item.getFinish().getName(),
                item.getFinish().isHandpainted(),
                item.getItemCode(),
                item.getStatus(),
                item.getProductionCost(),
                item.getListPrice());
    }
}
