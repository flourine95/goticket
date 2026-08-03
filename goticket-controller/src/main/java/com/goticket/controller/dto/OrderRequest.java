package com.goticket.controller.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OrderRequest(
        @NotNull(message = "userId must not be null")
        Long userId,

        @NotNull(message = "ticketId must not be null")
        Long ticketId,

        @Min(value = 1, message = "Minimum purchase quantity is 1")
        Integer quantity
) {}
