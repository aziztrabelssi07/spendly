package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.service.StatisticsService.Period;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The period boundaries decide which expenses a statistic counts, so they are worth pinning down. */
class StatisticsServiceTest {

    // Tuesday 17 November 2026
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 17);

    @Test
    void weekRunsMondayToSunday() {
        LocalDate start = StatisticsService.start(Period.WEEK, TODAY, 0);
        assertEquals(LocalDate.of(2026, 11, 16), start);
        assertEquals(LocalDate.of(2026, 11, 22), StatisticsService.end(Period.WEEK, start));
    }

    @Test
    void monthCoversTheWholeMonth() {
        LocalDate start = StatisticsService.start(Period.MONTH, TODAY, 0);
        assertEquals(LocalDate.of(2026, 11, 1), start);
        assertEquals(LocalDate.of(2026, 11, 30), StatisticsService.end(Period.MONTH, start));
    }

    @Test
    void previousMonthAcrossAYearBoundary() {
        LocalDate start = StatisticsService.start(Period.MONTH, LocalDate.of(2026, 1, 15), -1);
        assertEquals(LocalDate.of(2025, 12, 1), start);
        assertEquals(LocalDate.of(2025, 12, 31), StatisticsService.end(Period.MONTH, start));
    }

    @Test
    void yearCoversJanuaryToDecember() {
        LocalDate start = StatisticsService.start(Period.YEAR, TODAY, -1);
        assertEquals(LocalDate.of(2025, 1, 1), start);
        assertEquals(LocalDate.of(2025, 12, 31), StatisticsService.end(Period.YEAR, start));
    }
}
