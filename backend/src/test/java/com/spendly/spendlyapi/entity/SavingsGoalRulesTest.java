package com.spendly.spendlyapi.entity;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules behind a manual savings goal: progress, completion and safe withdrawals. */
class SavingsGoalRulesTest {

    private static final BigDecimal TARGET = new BigDecimal("100.000");

    private static SavingsGoal goal() {
        return new SavingsGoal(null, "Trip", null, TARGET, null);
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    @Test
    void aNewGoalStartsWithNothingSaved() {
        SavingsGoal goal = goal();
        assertEquals(0, goal.getSavedAmount().signum());
        assertEquals(TARGET, goal.remaining());
        assertEquals("ON_TRACK", goal.status());
    }

    @Test
    void depositsAddToTheSavedAmount() {
        SavingsGoal goal = goal();
        goal.deposit(amount("40"));
        assertEquals(amount("40.000"), goal.getSavedAmount());
        assertEquals(amount("60.000"), goal.remaining());
        assertEquals(40.0, goal.progressPercent());
    }

    @Test
    void withdrawingNeverTakesMoreThanIsSaved() {
        SavingsGoal goal = goal();
        goal.deposit(amount("40"));

        assertFalse(goal.canWithdraw(amount("40.001")));
        assertFalse(goal.canWithdraw(amount("0")));
        assertFalse(goal.canWithdraw(amount("-5")));
        assertTrue(goal.canWithdraw(amount("40")));

        goal.withdraw(amount("40"));
        assertEquals(0, goal.getSavedAmount().signum());
    }

    @Test
    void reachingTheTargetCompletesTheGoal() {
        SavingsGoal goal = goal();
        goal.deposit(amount("100"));
        assertEquals("COMPLETED", goal.status());
        assertEquals(0, goal.remaining().signum());
    }

    @Test
    void editingKeepsTheSavedMoneyAndCanAddADeadline() {
        SavingsGoal goal = goal();
        goal.deposit(amount("25"));

        LocalDate deadline = LocalDate.of(2027, 6, 30);
        goal.update("Holiday", amount("250"), deadline);

        assertEquals("Holiday", goal.getName());
        assertEquals(amount("250"), goal.getTargetAmount());
        assertEquals(amount("25.000"), goal.getSavedAmount());
        assertEquals(deadline, goal.getDeadline());
    }
}
