package com.spendly.spendlyapi.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** X-03: search and filter by merchant, category, period and amount. */
class ExpenseFilterTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 10);
    private static final BigDecimal TOTAL = new BigDecimal("42.500");

    private static boolean matches(ExpenseFilter f) {
        return f.matches("Café de Paris", "RESTAURANT", "Restaurants et cafés", DAY, TOTAL);
    }

    @Test
    void noFilterKeepsEverything() {
        assertTrue(matches(ExpenseFilter.none()));
        assertTrue(ExpenseFilter.none().matches(null, null, null, null, null));
    }

    @Test
    void textSearchIgnoresCaseAndAccents() {
        assertTrue(matches(new ExpenseFilter("CAFE", null, null, null, null, null)));
        assertTrue(matches(new ExpenseFilter("paris", null, null, null, null, null)));
        assertFalse(matches(new ExpenseFilter("pharmacie", null, null, null, null, null)));
    }

    @Test
    void textSearchAlsoLooksAtTheCategoryName() {
        assertTrue(matches(new ExpenseFilter("restaurants", null, null, null, null, null)));
    }

    @Test
    void arabicTextIsSearchable() {
        ExpenseFilter f = new ExpenseFilter("المطاعم", null, null, null, null, null);
        assertTrue(f.matches("مقهى", "RESTAURANT", "المطاعم والمقاهي", DAY, TOTAL));
    }

    @Test
    void categoryMustBeTheSame() {
        assertTrue(matches(new ExpenseFilter(null, "restaurant", null, null, null, null)));
        assertFalse(matches(new ExpenseFilter(null, "GROCERIES", null, null, null, null)));
    }

    @Test
    void periodBoundsAreIncluded() {
        assertTrue(matches(new ExpenseFilter(null, null, DAY, DAY, null, null)));
        assertFalse(matches(new ExpenseFilter(null, null, DAY.plusDays(1), null, null, null)));
        assertFalse(matches(new ExpenseFilter(null, null, null, DAY.minusDays(1), null, null)));
    }

    @Test
    void anExpenseWithoutDateIsLeftOutWhenAPeriodIsGiven() {
        ExpenseFilter f = new ExpenseFilter(null, null, DAY, null, null, null);
        assertFalse(f.matches("x", "OTHER", "Other", null, TOTAL));
    }

    @Test
    void amountBoundsAreIncluded() {
        assertTrue(matches(new ExpenseFilter(null, null, null, null, TOTAL, TOTAL)));
        assertFalse(matches(new ExpenseFilter(null, null, null, null, new BigDecimal("42.501"), null)));
        assertFalse(matches(new ExpenseFilter(null, null, null, null, null, new BigDecimal("42.499"))));
    }

    @Test
    void allGivenCriteriaMustMatchTogether() {
        ExpenseFilter f = new ExpenseFilter("cafe", "RESTAURANT", DAY.minusDays(3), DAY.plusDays(3),
                BigDecimal.TEN, BigDecimal.valueOf(100));
        assertTrue(matches(f));
        ExpenseFilter tooCheap = new ExpenseFilter("cafe", "RESTAURANT", DAY.minusDays(3), DAY.plusDays(3),
                BigDecimal.valueOf(50), BigDecimal.valueOf(100));
        assertFalse(matches(tooCheap));
    }

    @Test
    void impossibleRangesAreDetected() {
        assertTrue(ExpenseFilter.none().isConsistent());
        assertFalse(new ExpenseFilter(null, null, DAY.plusDays(1), DAY, null, null).isConsistent());
        assertFalse(new ExpenseFilter(null, null, null, null, BigDecimal.TEN, BigDecimal.ONE).isConsistent());
        assertEquals(true, new ExpenseFilter(null, null, DAY, DAY, TOTAL, TOTAL).isConsistent());
    }
}
