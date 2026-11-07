package com.spendly.spendlyapi.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateLanguageRequest(@NotBlank String languageCode) {}