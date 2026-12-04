package com.spendly.spendlyapi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One savings goal with its progress and, when a deadline is set, its monthly pace. */
public record SavingsGoalResponse(
        Long id,
        String name,
        BigDecimal targetAmount,
        BigDecimal savedAmount,
        BigDecimal remainingAmount,
        double percent,
        String status,
        String currencyCode,
        LocalDate createdAt,
        LocalDate deadline,
        BigDecimal monthlyTarget,
        Boolean onTrack,
        BigDecimal behindAmount
) {}
