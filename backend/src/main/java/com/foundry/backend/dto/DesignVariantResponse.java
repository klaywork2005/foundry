package com.foundry.backend.dto;

import java.math.BigDecimal;

public record DesignVariantResponse(
        Long designId,
        String designName,
        Integer sizeInches,
        String finishCode,
        String finishName,
        boolean handpainted,
        BigDecimal price
) {
}
