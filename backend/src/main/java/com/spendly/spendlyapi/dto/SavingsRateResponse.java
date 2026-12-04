package com.spendly.spendlyapi.dto;

import java.math.BigDecimal;

/**
 * How much of this month's spending was saved, net of withdrawals, and the same figure for last
 * month so the screen can show a trend.
 */
public record SavingsRateResponse(
        BigDecimal savedThisMonth,
        BigDecimal spentThisMonth,
        int percent,
        int previousPercent,
        String currencyCode
) {}
