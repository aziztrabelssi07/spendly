package com.spendly.spendlyapi.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Adds money to, or takes it back from, a savings goal. Only an app-side record, never a transfer. */
public record SavingsDepositRequest(
        @NotNull @DecimalMin(value = "0.001") @Digits(integer = 10, fraction = 3) BigDecimal amount,
        @Size(max = 200) String note
) {}
