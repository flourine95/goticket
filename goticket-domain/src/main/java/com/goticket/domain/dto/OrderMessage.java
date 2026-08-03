package com.goticket.domain.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

public record OrderMessage(
        String orderId,
        Long userId,
        Long ticketId,
        Integer quantity,
        BigDecimal totalPrice,
        Instant timestamp
) implements Serializable {}
