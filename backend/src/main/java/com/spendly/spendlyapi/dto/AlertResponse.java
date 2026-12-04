package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.AlertType;
import com.spendly.spendlyapi.entity.BudgetPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * B-03: a budget alert. The category name is already in the user's language; the app builds the
 * sentence from the type and the figures so it follows the app language too.
 */
public record AlertResponse(Long id, AlertType type, Long budgetId,
                            String categoryCode, String categoryName,
                            BudgetPeriod period, BigDecimal threshold, BigDecimal spent,
                            String currencyCode, LocalDate date, boolean read) {}
