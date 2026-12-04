package com.spendly.spendlyapi.dto;

import java.math.BigDecimal;

/**
 * Easy suggestion: a share of the monthly budget that is still unused. It is advice only: the
 * backend never moves money.
 */
public record SavingsSuggestionResponse(
        BigDecimal leftoverAmount,
        BigDecimal amount,
        String currencyCode,
        int percent
) {}
