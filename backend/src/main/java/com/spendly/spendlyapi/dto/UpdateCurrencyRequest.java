package com.spendly.spendlyapi.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateCurrencyRequest(@NotBlank String currencyCode) {}