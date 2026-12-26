package com.foundry.backend.dto;

public record CreateProductDesignRequest(
        String skuPrefix,
        String name,
        String description
) {
}
