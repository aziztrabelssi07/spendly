package com.spendly.spendlyapi.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Raised when spending gets close to (or goes over) a budget (B-03). */
@Entity
@Table(name = "budget_alert")
@Getter
@NoArgsConstructor
public class BudgetAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private Budget budget;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertType type;

    /** What had been spent in the period when the alert was raised. */
    @Column(nullable = false, precision = 13, scale = 3)
    private BigDecimal amount;

    @Column(name = "alert_date", nullable = false)
    private LocalDate date;

    /** First day of the budget period this alert belongs to (one alert per level and period). */
    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    public BudgetAlert(Budget budget, AlertType type, BigDecimal amount, LocalDate date, LocalDate periodStart) {
        this.budget = budget;
        this.type = type;
        this.amount = amount;
        this.date = date;
        this.periodStart = periodStart;
    }
}
