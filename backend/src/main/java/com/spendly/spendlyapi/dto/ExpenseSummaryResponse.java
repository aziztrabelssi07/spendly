package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.Expense;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One line of the expense history (X-01): just what the list needs. */
public record ExpenseSummaryResponse(Long id, String merchant, LocalDate date,
                                     BigDecimal totalAmount, String currencyCode,
                                     String categoryCode, String categoryName,
                                     boolean inconsistent) {

    public static ExpenseSummaryResponse from(Expense e, String categoryName) {
        return new ExpenseSummaryResponse(
                e.getId(), e.getMerchant(), e.getDate(), e.getTotalAmount(),
                e.getCurrency() == null ? null : e.getCurrency().getCode(),
                e.getCategory() == null ? null : e.getCategory().getCode(),
                categoryName, e.isInconsistent());
    }
}
