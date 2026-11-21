package com.spendly.spendlyapi.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "expense")
@Getter
@NoArgsConstructor
public class Expense {

    /** Two amounts closer than this (2 hundredths) count as equal: receipts round. */
    private static final BigDecimal TOLERANCE = new BigDecimal("0.02");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", unique = true)
    private Ticket ticket;

    @Column(length = 255)
    private String merchant;

    @Column(name = "expense_date")
    private LocalDate date;

    @Column(name = "total_amount", precision = 13, scale = 3)
    private BigDecimal totalAmount;

    @Column(name = "tax_amount", precision = 13, scale = 3)
    private BigDecimal taxAmount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "currency_id")
    private Currency currency;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExpenseStatus status;

    @Column(nullable = false)
    private boolean inconsistent;

    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ExpenseItem> items = new ArrayList<>();

    /** An expense extracted from a ticket always starts PENDING (story V-04). */
    public Expense(User user, Ticket ticket) {
        this.user = user;
        this.ticket = ticket;
        this.status = ExpenseStatus.PENDING;
    }

    public void fill(String merchant, LocalDate date, BigDecimal totalAmount,
                     BigDecimal taxAmount, Currency currency, Category category) {
        this.merchant = merchant;
        this.date = date;
        this.totalAmount = totalAmount;
        this.taxAmount = taxAmount;
        this.currency = currency;
        this.category = category;
    }

    public void addItem(String name, int quantity, BigDecimal price) {
        items.add(new ExpenseItem(this, name, quantity, price));
    }

    public void clearItems() {
        items.clear();
    }

    /** V-02: an expense needs at least a total and a date to be kept. */
    public boolean hasMinimumData() {
        return totalAmount != null && date != null;
    }

    /** Only the user can do this, and only with the minimum data (V-02, V-04). */
    public void validate() {
        if (!hasMinimumData()) {
            throw new IllegalStateException("An expense needs a total and a date");
        }
        this.status = ExpenseStatus.VALIDATED;
    }

    /**
     * V-03: does the total match the items (+ taxes)? Updates the stored flag.
     * Many receipts print prices that already include tax, so both "items + taxes"
     * and "items alone" count as a match. If we cannot check (no items, a missing
     * price, no total), we do not warn. Returns true when the expense is consistent.
     */
    public boolean checkConsistency() {
        this.inconsistent = computeInconsistent();
        return !inconsistent;
    }

    private boolean computeInconsistent() {
        if (totalAmount == null || items.isEmpty()) return false;
        BigDecimal sum = BigDecimal.ZERO;
        for (ExpenseItem item : items) {
            if (item.getPrice() == null) return false;
            sum = sum.add(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        BigDecimal tax = taxAmount == null ? BigDecimal.ZERO : taxAmount;
        boolean matchesWithTax = totalAmount.subtract(sum.add(tax)).abs().compareTo(TOLERANCE) <= 0;
        boolean matchesWithoutTax = totalAmount.subtract(sum).abs().compareTo(TOLERANCE) <= 0;
        return !(matchesWithTax || matchesWithoutTax);
    }
}
