package com.spendly.spendlyapi.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ExtractionResult(String merchant,
                               String date,          // yyyy-MM-dd, or null
                               String currency,      // ISO code such as TND, or null
                               String category,      // a category code such as GROCERIES, or null
                               List<Item> items,
                               BigDecimal taxAmount,
                               BigDecimal totalAmount) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(String name, Integer quantity, BigDecimal price) {}
}
