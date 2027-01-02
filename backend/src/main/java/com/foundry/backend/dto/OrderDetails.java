package com.foundry.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record OrderDetails(
        @Size(max = 150) String customer,
        @Email @Size(max = 254) String email,
        @Size(max = 500) String address,
        LocalDate shipBy,
        @Size(max = 50) String payment,
        @Size(max = 500) String note,
        @Size(max = 1000) String plan,
        @Size(max = 80) String carrier,
        @Size(max = 80) String service,
        @Size(max = 80) String tracking,
        @Size(max = 100) String packaging,
        LocalDate shipDate,
        @Size(max = 80) String printer,
        @Size(max = 80) String material,
        @jakarta.validation.constraints.Positive Integer trays,
        @jakarta.validation.constraints.Positive Integer grams,
        Boolean inspected
) {}
