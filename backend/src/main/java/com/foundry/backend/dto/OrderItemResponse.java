package com.foundry.backend.dto;

import com.foundry.backend.entity.OrderItem;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long physicalItemId,
        String itemCode,
        String designName,
        Integer sizeInches,
        String finishName,
        BigDecimal unitPrice
) {
    public static OrderItemResponse from(OrderItem line) {
        var item = line.getPhysicalItem();
        return new OrderItemResponse(
                line.getId(),
                item.getId(),
                item.getItemCode(),
                item.getDesign().getName(),
                item.getSize().getSizeInches(),
                item.getFinish().getName(),
                line.getUnitPrice());
    }
}
