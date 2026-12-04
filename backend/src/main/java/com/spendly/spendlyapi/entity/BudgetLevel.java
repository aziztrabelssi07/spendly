package com.spendly.spendlyapi.entity;

import java.math.BigDecimal;

/** How much of a budget is used (B-02): fine, close to the limit (90% or more), or over it. */
public enum BudgetLevel {
    OK, NEAR, EXCEEDED;

    /** From this share of the threshold, the user is warned. */
    public static final BigDecimal NEAR_RATIO = new BigDecimal("0.90");

    /** Spending equal to the threshold is not yet "exceeded": only going over it is. */
    public static BudgetLevel of(BigDecimal spent, BigDecimal threshold) {
        if (spent.compareTo(threshold) > 0) return EXCEEDED;
        if (spent.compareTo(threshold.multiply(NEAR_RATIO)) >= 0) return NEAR;
        return OK;
    }
}
