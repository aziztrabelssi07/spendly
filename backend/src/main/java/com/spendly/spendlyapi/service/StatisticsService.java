package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.StatisticsResponse;
import com.spendly.spendlyapi.dto.StatisticsResponse.CategoryStat;
import com.spendly.spendlyapi.entity.CategoryTranslation;
import com.spendly.spendlyapi.entity.ExpenseStatus;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.CategoryTotal;
import com.spendly.spendlyapi.repository.CategoryTranslationRepository;
import com.spendly.spendlyapi.repository.ExpenseRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatisticsService {

    /** Same code as the app and the budget period of the domain model (week, month, year). */
    public enum Period { WEEK, MONTH, YEAR }

    private static final String OTHER = "OTHER";

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final CategoryTranslationRepository translationRepository;

    /**
     * @param periodName WEEK, MONTH or YEAR
     * @param offset     0 = the current period, -1 = the one before, and so on (never in the future)
     * @param currency   the currency to total; the user's default currency when absent
     */
    @Transactional(readOnly = true)
    public StatisticsResponse compute(Long userId, String periodName, int offset, String currency) {
        Period period = parsePeriod(periodName);
        if (offset > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "offset cannot be in the future");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        LocalDate today = LocalDate.now();
        LocalDate from = start(period, today, offset);
        LocalDate to = end(period, from);

        List<String> available = expenseRepository.findCurrencyCodes(userId, ExpenseStatus.VALIDATED, from, to);

        // Requested currency, else the user's default, else the only/first one that has data
        String chosen = currency == null || currency.isBlank()
                ? user.getCurrency().getCode()
                : currency.strip().toUpperCase(Locale.ROOT);
        if (currency == null || currency.isBlank()) {
            if (!available.contains(chosen) && !available.isEmpty()) chosen = available.get(0);
        }

        List<CategoryTotal> rows = expenseRepository
                .sumByCategory(userId, ExpenseStatus.VALIDATED, chosen, from, to);
        long count = expenseRepository.countInPeriod(userId, ExpenseStatus.VALIDATED, chosen, from, to);

        Map<String, String> names = new HashMap<>();
        for (CategoryTranslation t : translationRepository.findAllForLanguage(user.getLanguage().getId())) {
            names.put(t.getCategory().getCode(), t.getName());
        }

        // A null category (should not happen) is counted as OTHER; merge it with the real OTHER row
        Map<String, BigDecimal> byCode = new HashMap<>();
        for (CategoryTotal row : rows) {
            String code = row.categoryCode() == null ? OTHER : row.categoryCode();
            byCode.merge(code, row.total() == null ? BigDecimal.ZERO : row.total(), BigDecimal::add);
        }
        BigDecimal total = byCode.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<CategoryStat> categories = byCode.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue(Comparator.reverseOrder()))
                .map(e -> new CategoryStat(e.getKey(), names.getOrDefault(e.getKey(), e.getKey()),
                        e.getValue().setScale(3, RoundingMode.HALF_UP), percent(e.getValue(), total)))
                .toList();

        return new StatisticsResponse(period.name(), from, to, chosen, available,
                total.setScale(3, RoundingMode.HALF_UP), count, categories);
    }

    private static Period parsePeriod(String name) {
        try {
            return Period.valueOf(name == null ? "MONTH" : name.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "period must be WEEK, MONTH or YEAR");
        }
    }

    /** First day of the period, `offset` periods away from today. Weeks run Monday to Sunday. */
    static LocalDate start(Period period, LocalDate today, int offset) {
        return switch (period) {
            case WEEK -> today.with(DayOfWeek.MONDAY).plusWeeks(offset);
            case MONTH -> today.withDayOfMonth(1).plusMonths(offset);
            case YEAR -> today.withDayOfYear(1).plusYears(offset);
        };
    }

    static LocalDate end(Period period, LocalDate start) {
        return switch (period) {
            case WEEK -> start.plusDays(6);
            case MONTH -> start.plusMonths(1).minusDays(1);
            case YEAR -> start.plusYears(1).minusDays(1);
        };
    }

    private static double percent(BigDecimal part, BigDecimal total) {
        if (total.signum() == 0) return 0;
        return part.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue();
    }
}
