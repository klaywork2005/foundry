package com.foundry.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreatePhysicalItemRequest(
        @NotNull(message = "Design ID is required")
        Long designId,

        @NotNull(message = "Size in inches is required")
        @Positive(message = "Size must be positive")
        Integer sizeInches,

        @NotBlank(message = "Finish code is required")
        @Size(max = 10, message = "Finish code must be 10 characters or fewer")
        String finishCode,

        @NotBlank(message = "Item code is required")
        @Size(max = 40, message = "Item code must be 40 characters or fewer")
        String itemCode,

        @DecimalMin(value = "0.00", message = "Production cost cannot be negative")
        BigDecimal productionCost
) {
}
