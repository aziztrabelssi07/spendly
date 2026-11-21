package com.spendly.spendlyapi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Spending over one period (ST-01) split by category (ST-02), in ONE currency:
 * amounts in different currencies are never added together. Only validated expenses
 * are counted (ST-04).
 */
public record StatisticsResponse(String period, LocalDate from, LocalDate to,
                                 String currencyCode, List<String> availableCurrencies,
                                 BigDecimal total, long expenseCount,
                                 List<CategoryStat> categories) {

    public record CategoryStat(String code, String name, BigDecimal total, double percent) {}
}
