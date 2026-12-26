package com.foundry.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProductDesignRequest(
        @NotBlank(message = "SKU prefix is required")
        @Size(max = 20, message = "SKU prefix must be 20 characters or fewer")
        String skuPrefix,

        @NotBlank(message = "Design name is required")
        @Size(max = 150, message = "Design name must be 150 characters or fewer")
        String name,

        String description
) {
}
