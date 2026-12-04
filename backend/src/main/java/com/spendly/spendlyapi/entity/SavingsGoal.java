package com.spendly.spendlyapi.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * A manual savings goal. This only tracks money the user says they saved: no bank account is
 * touched and no real transfer is made.
 */
@Entity
@Table(name = "savings_goal")
@Getter
@NoArgsConstructor
public class SavingsGoal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 120)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "currency_id", nullable = false)
    private Currency currency;

    @Column(name = "target_amount", nullable = false, precision = 13, scale = 3)
    private BigDecimal targetAmount;

    @Column(name = "saved_amount", nullable = false, precision = 13, scale = 3)
    private BigDecimal savedAmount;

    @Column(name = "created_at", nullable = false)
    private LocalDate createdAt;

    /** Optional target date. When set, the screen can show a monthly pace. */
    @Column(name = "deadline")
    private LocalDate deadline;

    public SavingsGoal(User user, String name, Currency currency, BigDecimal targetAmount, LocalDate deadline) {
        this.user = user;
        this.name = name;
        this.currency = currency;
        this.targetAmount = targetAmount;
        this.savedAmount = BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
        this.createdAt = LocalDate.now();
        this.deadline = deadline;
    }

    public void deposit(BigDecimal amount) {
        this.savedAmount = savedAmount.add(amount);
    }

    /** Takes money back out. The service checks the amount first; saved money never goes below zero. */
    public void withdraw(BigDecimal amount) {
        this.savedAmount = savedAmount.subtract(amount);
    }

    public boolean canWithdraw(BigDecimal amount) {
        return amount.signum() > 0 && savedAmount.compareTo(amount) >= 0;
    }

    /** Renames the goal or changes its target and deadline. The money already saved is never touched. */
    public void update(String name, BigDecimal targetAmount, LocalDate deadline) {
        this.name = name;
        this.targetAmount = targetAmount;
        this.deadline = deadline;
    }

    public BigDecimal remaining() {
        BigDecimal left = targetAmount.subtract(savedAmount);
        return left.signum() < 0 ? BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP) : left;
    }

    public double progressPercent() {
        if (targetAmount == null || targetAmount.signum() <= 0) return 0.0;
        return savedAmount.multiply(BigDecimal.valueOf(100))
                .divide(targetAmount, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public String status() {
        if (savedAmount.compareTo(targetAmount) >= 0) return "COMPLETED";
        return progressPercent() >= 90.0 ? "NEAR" : "ON_TRACK";
    }
}
