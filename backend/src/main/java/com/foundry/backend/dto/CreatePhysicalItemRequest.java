package com.foundry.backend.dto;

import java.math.BigDecimal;

public record CreatePhysicalItemRequest(
        Long designId,
        Integer sizeInches,
        String finishCode,
        String itemCode,
        BigDecimal productionCost
) {
}
