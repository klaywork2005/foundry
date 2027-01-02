package com.foundry.backend.entity;

import com.foundry.backend.dto.OrderDetails;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import tools.jackson.databind.json.JsonMapper;

/** Keep optional order form fields together in the existing details column. */
@Converter
public class OrderDetailsConverter implements AttributeConverter<OrderDetails, String> {
    private final JsonMapper json = JsonMapper.builder().build();

    @Override
    public String convertToDatabaseColumn(OrderDetails details) {
        return details == null ? null : json.writeValueAsString(details);
    }

    @Override
    public OrderDetails convertToEntityAttribute(String text) {
        return text == null ? null : json.readValue(text, OrderDetails.class);
    }
}
