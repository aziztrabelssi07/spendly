package com.spendly.spendlyapi.repository;

import java.math.BigDecimal;

/** One row of the "spending by category" query: the category code and the sum of its totals. */
public record CategoryTotal(String categoryCode, BigDecimal total) {}
