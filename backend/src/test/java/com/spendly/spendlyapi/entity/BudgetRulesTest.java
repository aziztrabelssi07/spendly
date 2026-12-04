package com.spendly.spendlyapi.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** B-02: the 90% warning and the "exceeded" line, and the period windows alerts depend on. */
class BudgetRulesTest {

    private static final BigDecimal LIMIT = new BigDecimal("100.000");

    private static BudgetLevel level(String spent) {
        return BudgetLevel.of(new BigDecimal(spent), LIMIT);
    }

    @Test
    void belowNinetyPercentIsFine() {
        assertEquals(BudgetLevel.OK, level("0"));
        assertEquals(BudgetLevel.OK, level("89.999"));
    }

    @Test
    void fromNinetyPercentTheUserIsWarned() {
        assertEquals(BudgetLevel.NEAR, level("90"));
        assertEquals(BudgetLevel.NEAR, level("99.999"));
    }

    @Test
    void reachingTheLimitExactlyIsNotYetExceeded() {
        assertEquals(BudgetLevel.NEAR, level("100"));
    }

    @Test
    void goingOverTheLimitIsExceeded() {
        assertEquals(BudgetLevel.EXCEEDED, level("100.001"));
        assertEquals(BudgetLevel.EXCEEDED, level("250"));
    }

    // Tuesday 17 November 2026
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 17);

    @Test
    void weeklyBudgetRunsMondayToSunday() {
        LocalDate start = BudgetPeriod.WEEKLY.start(TODAY);
        assertEquals(LocalDate.of(2026, 11, 16), start);
        assertEquals(LocalDate.of(2026, 11, 22), BudgetPeriod.WEEKLY.end(start));
    }

    @Test
    void monthlyBudgetCoversTheWholeMonth() {
        LocalDate start = BudgetPeriod.MONTHLY.start(TODAY);
        assertEquals(LocalDate.of(2026, 11, 1), start);
        assertEquals(LocalDate.of(2026, 11, 30), BudgetPeriod.MONTHLY.end(start));
    }

    @Test
    void yearlyBudgetCoversJanuaryToDecember() {
        LocalDate start = BudgetPeriod.YEARLY.start(TODAY);
        assertEquals(LocalDate.of(2026, 1, 1), start);
        assertEquals(LocalDate.of(2026, 12, 31), BudgetPeriod.YEARLY.end(start));
    }

    @Test
    void aWeekCanStartInTheYearBefore() {
        // Friday 1 January 2027: its week began on Monday 28 December 2026
        LocalDate start = BudgetPeriod.WEEKLY.start(LocalDate.of(2027, 1, 1));
        assertEquals(LocalDate.of(2026, 12, 28), start);
        assertEquals(LocalDate.of(2027, 1, 3), BudgetPeriod.WEEKLY.end(start));
    }
}
