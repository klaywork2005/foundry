package com.foundry.backend.dto;

import com.foundry.backend.entity.PhysicalItemStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateItemStatusRequest(
        @NotNull(message = "Status is required")
        PhysicalItemStatus status
) {
}
