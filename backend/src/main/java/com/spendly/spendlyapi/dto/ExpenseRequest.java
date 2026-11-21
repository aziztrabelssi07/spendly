package com.spendly.spendlyapi.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What the user sends when validating an expense (V-01). The date and the total are
 * optional here so the SERVICE can refuse them with a clear 422 (V-02).
 */
public record ExpenseRequest(
        @Size(max = 255) String merchant,
        LocalDate date,
        @PositiveOrZero @Digits(integer = 10, fraction = 3) BigDecimal totalAmount,
        @PositiveOrZero @Digits(integer = 10, fraction = 3) BigDecimal taxAmount,
        @Size(min = 3, max = 3) String currencyCode,
        @Size(max = 30) String categoryCode,
        @NotNull @Size(max = 100) List<@Valid Item> items) {

    public record Item(
            @NotBlank @Size(max = 255) String name,
            @Min(1) @Max(9999) int quantity,
            @PositiveOrZero @Digits(integer = 10, fraction = 3) BigDecimal price) {}
}
