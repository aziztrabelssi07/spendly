package com.spendly.spendlyapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One movement on a savings goal. The goal also keeps a denormalized saved amount; this ledger is
 * the history behind it and lets a deposit be undone.
 */
@Entity
@Table(name = "savings_deposit")
@Getter
@NoArgsConstructor
public class SavingsDeposit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goal_id", nullable = false)
    private SavingsGoal goal;

    @Column(nullable = false, precision = 13, scale = 3)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SavingsMovementType type;

    @Column(length = 200)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public SavingsDeposit(SavingsGoal goal, BigDecimal amount, SavingsMovementType type, String note) {
        this.goal = goal;
        this.amount = amount;
        this.type = type;
        this.note = note;
        this.createdAt = LocalDateTime.now();
    }
}
