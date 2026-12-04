package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.BudgetPeriod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** B-01: a threshold for one category and one period. */
public record BudgetRequest(
        @NotBlank @Size(max = 30) String categoryCode,
        @NotNull BudgetPeriod period,
        @NotNull @DecimalMin(value = "0.001") @Digits(integer = 10, fraction = 3) BigDecimal threshold) {}
