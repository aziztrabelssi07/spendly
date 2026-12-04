package com.spendly.spendlyapi.entity;

import java.time.DayOfWeek;
import java.time.LocalDate;

/** How long a budget lasts. Weeks run Monday to Sunday, like the statistics. */
public enum BudgetPeriod {
    WEEKLY, MONTHLY, YEARLY;

    /** First day of the period that contains {@code day}. */
    public LocalDate start(LocalDate day) {
        return switch (this) {
            case WEEKLY -> day.with(DayOfWeek.MONDAY);
            case MONTHLY -> day.withDayOfMonth(1);
            case YEARLY -> day.withDayOfYear(1);
        };
    }

    /** Last day (included) of the period that starts on {@code start}. */
    public LocalDate end(LocalDate start) {
        return switch (this) {
            case WEEKLY -> start.plusDays(6);
            case MONTHLY -> start.plusMonths(1).minusDays(1);
            case YEARLY -> start.plusYears(1).minusDays(1);
        };
    }
}
