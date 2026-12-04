package com.spendly.spendlyapi.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * A spending limit for one category over one period (B-01). Only validated expenses in the
 * budget's currency count against it; amounts in different currencies are never mixed.
 */
@Entity
@Table(name = "budget")
@Getter
@NoArgsConstructor
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "currency_id", nullable = false)
    private Currency currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private BudgetPeriod period;

    @Column(nullable = false, precision = 13, scale = 3)
    private BigDecimal threshold;

    public Budget(User user, Category category, Currency currency, BudgetPeriod period, BigDecimal threshold) {
        this.user = user;
        this.category = category;
        this.currency = currency;
        this.period = period;
        this.threshold = threshold;
    }

    public BudgetLevel level(BigDecimal spent) {
        return BudgetLevel.of(spent, threshold);
    }

    public boolean isExceeded(BigDecimal spent) {
        return level(spent) == BudgetLevel.EXCEEDED;
    }

    /** Close to the limit (90% or more) without having passed it. */
    public boolean isNear(BigDecimal spent) {
        return level(spent) == BudgetLevel.NEAR;
    }
}
