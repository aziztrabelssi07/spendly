package com.spendly.spendlyapi.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One line of a goal's history. */
public record SavingsMovementResponse(
        Long id,
        BigDecimal amount,
        String type,
        String note,
        LocalDateTime createdAt
) {}
