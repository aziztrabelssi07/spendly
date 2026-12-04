package com.spendly.spendlyapi.dto;

import com.spendly.spendlyapi.entity.Expense;
import com.spendly.spendlyapi.entity.ExpenseStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ExpenseResponse(Long id, Long ticketId, String merchant, LocalDate date,
                              BigDecimal totalAmount, BigDecimal taxAmount,
                              String currencyCode, String categoryCode, String categoryName,
                              ExpenseStatus status, boolean inconsistent,
                              List<Item> items, List<AlertResponse> alerts) {

    public record Item(String name, int quantity, BigDecimal price) {}

    public static ExpenseResponse from(Expense e, String categoryName) {
        return new ExpenseResponse(
                e.getId(),
                e.getTicket() == null ? null : e.getTicket().getId(),   // X-02: lets the app load the ticket image
                e.getMerchant(), e.getDate(),
                e.getTotalAmount(), e.getTaxAmount(),
                e.getCurrency() == null ? null : e.getCurrency().getCode(),
                e.getCategory() == null ? null : e.getCategory().getCode(),
                categoryName,
                e.getStatus(), e.isInconsistent(),
                e.getItems().stream()
                        .map(i -> new Item(i.getName(), i.getQuantity(), i.getPrice()))
                        .toList(),
                List.of());
    }

    /** B-03: the budget alerts this save has just raised (empty when it raised none). */
    public ExpenseResponse withAlerts(List<AlertResponse> raised) {
        return new ExpenseResponse(id, ticketId, merchant, date, totalAmount, taxAmount,
                currencyCode, categoryCode, categoryName, status, inconsistent, items, raised);
    }
}
