package com.foundry.backend.dto;

import jakarta.validation.Valid;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateOrderRequest(
        @NotBlank(message = "Order number is required")
        @Size(max = 40, message = "Order number must be 40 characters or fewer")
        String orderNumber,

        @NotBlank(message = "Channel is required")
        @Size(max = 30, message = "Channel must be 30 characters or fewer")
        String channel,

        @NotEmpty(message = "At least one physical item ID is required")
        List<Long> physicalItemIds,
        @Valid OrderDetails details
) {
    public CreateOrderRequest(String number, String channel, List<Long> ids) {
        this(number, channel, ids, null);
    }
}
