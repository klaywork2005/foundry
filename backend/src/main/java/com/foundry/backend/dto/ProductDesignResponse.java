package com.foundry.backend.dto;

import com.foundry.backend.entity.ProductDesign;

public record ProductDesignResponse(
        Long id,
        String skuPrefix,
        String name,
        String description,
        boolean active
) {
    public static ProductDesignResponse from(ProductDesign design) {
        return new ProductDesignResponse(
                design.getId(),
                design.getSkuPrefix(),
                design.getName(),
                design.getDescription(),
                design.isActive());
    }
}
