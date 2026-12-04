package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.BudgetLevel;
import com.spendly.spendlyapi.entity.BudgetPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;

/** B-02: a budget with how much of it the current period has used. */
public record BudgetResponse(Long id, String categoryCode, String categoryName,
                             BudgetPeriod period, BigDecimal threshold, String currencyCode,
                             BigDecimal spent, BigDecimal remaining, double percent,
                             BudgetLevel status, LocalDate periodStart, LocalDate periodEnd) {}
