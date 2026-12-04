package com.spendly.spendlyapi.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Creates a manual savings goal in the user's default currency, with an optional deadline. */
public record SavingsGoalRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull @DecimalMin(value = "0.001") @Digits(integer = 10, fraction = 3) BigDecimal targetAmount,
        LocalDate deadline
) {}
