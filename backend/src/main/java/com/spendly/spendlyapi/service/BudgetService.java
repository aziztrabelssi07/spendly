package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.AlertResponse;
import com.spendly.spendlyapi.dto.BudgetRequest;
import com.spendly.spendlyapi.dto.BudgetResponse;
import com.spendly.spendlyapi.entity.AlertType;
import com.spendly.spendlyapi.entity.Budget;
import com.spendly.spendlyapi.entity.BudgetAlert;
import com.spendly.spendlyapi.entity.BudgetLevel;
import com.spendly.spendlyapi.entity.Category;
import com.spendly.spendlyapi.entity.CategoryTranslation;
import com.spendly.spendlyapi.entity.Expense;
import com.spendly.spendlyapi.entity.ExpenseStatus;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.BudgetAlertRepository;
import com.spendly.spendlyapi.repository.BudgetRepository;
import com.spendly.spendlyapi.repository.CategoryRepository;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** B-01 (set a budget), B-02 (progress) and B-03 (alerts). */
@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final BudgetAlertRepository alertRepository;
    private final ExpenseRepository expenseRepository;
    private final CategoryRepository categoryRepository;
    private final CategoryTranslationRepository translationRepository;
    private final UserRepository userRepository;

    /** B-01: one budget per category and period. It is counted in the user's default currency. */
    @Transactional
    public BudgetResponse create(Long userId, BudgetRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        Category category = categoryRepository
                .findByCode(request.categoryCode().strip().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown category"));
        if (budgetRepository.existsByUserIdAndCategoryIdAndPeriod(userId, category.getId(), request.period())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You already have a budget for this category and period");
        }
        BigDecimal threshold = request.threshold().setScale(3, RoundingMode.HALF_UP);
        Budget budget = budgetRepository.save(
                new Budget(user, category, user.getCurrency(), request.period(), threshold));

        // The category may already be near or over the new limit: tell the user straight away
        LocalDate today = LocalDate.now();
        alertIfNeeded(budget, today);
        return toResponse(budget, categoryNames(user), today);
    }

    /** B-02: every budget with what the current period has used so far. */
    @Transactional(readOnly = true)
    public List<BudgetResponse> list(Long userId) {
        List<Budget> budgets = budgetRepository.findByUserIdOrderByCategoryIdAscPeriodAsc(userId);
        if (budgets.isEmpty()) return List.of();
        Map<String, String> names = categoryNames(budgets.get(0).getUser());
        LocalDate today = LocalDate.now();
        return budgets.stream().map(b -> toResponse(b, names, today)).toList();
    }

    /**
     * B-03: called after a validated expense is saved or edited. Raises an alert for every budget
     * of that category that has just become near or exceeded, and returns what it raised.
     */
    @Transactional
    public List<AlertResponse> checkAfterSave(Expense expense) {
        if (expense.getStatus() != ExpenseStatus.VALIDATED
                || expense.getCategory() == null || expense.getCurrency() == null
                || expense.getDate() == null || expense.getTotalAmount() == null) {
            return List.of();
        }
        User user = expense.getUser();
        LocalDate today = LocalDate.now();
        List<Budget> budgets = budgetRepository.findByUserIdAndCategoryIdAndCurrencyId(
                user.getId(), expense.getCategory().getId(), expense.getCurrency().getId());

        List<BudgetAlert> raised = new ArrayList<>();
        for (Budget budget : budgets) {
            LocalDate start = budget.getPeriod().start(today);
            LocalDate end = budget.getPeriod().end(start);
            // An old expense does not change what the current period has used
            if (expense.getDate().isBefore(start) || expense.getDate().isAfter(end)) continue;
            alertIfNeeded(budget, today).ifPresent(raised::add);
        }
        if (raised.isEmpty()) return List.of();

        Map<String, String> names = categoryNames(user);
        return raised.stream().map(a -> toAlertResponse(a, names)).toList();
    }

    /** One alert per level and period: a second expense in the same state stays quiet. */
    private Optional<BudgetAlert> alertIfNeeded(Budget budget, LocalDate today) {
        LocalDate start = budget.getPeriod().start(today);
        BigDecimal spent = spent(budget, start);
        AlertType type = switch (budget.level(spent)) {
            case OK -> null;
            case NEAR -> AlertType.NEAR_THRESHOLD;
            case EXCEEDED -> AlertType.EXCEEDED;
        };
        if (type == null) return Optional.empty();
        if (alertRepository.existsByBudgetIdAndTypeAndPeriodStart(budget.getId(), type, start)) {
            return Optional.empty();
        }
        // "Exceeded" already says more than "near": no near alert once the budget was exceeded
        if (type == AlertType.NEAR_THRESHOLD
                && alertRepository.existsByBudgetIdAndTypeAndPeriodStart(budget.getId(), AlertType.EXCEEDED, start)) {
            return Optional.empty();
        }
        return Optional.of(alertRepository.save(new BudgetAlert(budget, type, spent, today, start)));
    }

    private BigDecimal spent(Budget budget, LocalDate start) {
        BigDecimal sum = expenseRepository.sumSpent(
                budget.getUser().getId(), ExpenseStatus.VALIDATED,
                budget.getCategory().getId(), budget.getCurrency().getId(),
                start, budget.getPeriod().end(start));
        return sum == null ? BigDecimal.ZERO : sum;
    }

    private BudgetResponse toResponse(Budget budget, Map<String, String> names, LocalDate today) {
        LocalDate start = budget.getPeriod().start(today);
        LocalDate end = budget.getPeriod().end(start);
        BigDecimal spent = spent(budget, start).setScale(3, RoundingMode.HALF_UP);
        BigDecimal threshold = budget.getThreshold();
        double percent = spent.multiply(BigDecimal.valueOf(100))
                .divide(threshold, 1, RoundingMode.HALF_UP).doubleValue();
        String code = budget.getCategory().getCode();
        return new BudgetResponse(budget.getId(), code, names.getOrDefault(code, code),
                budget.getPeriod(), threshold, budget.getCurrency().getCode(),
                spent, threshold.subtract(spent), percent, budget.level(spent), start, end);
    }

    private AlertResponse toAlertResponse(BudgetAlert alert, Map<String, String> names) {
        Budget budget = alert.getBudget();
        String code = budget.getCategory().getCode();
        return new AlertResponse(alert.getId(), alert.getType(), budget.getId(),
                code, names.getOrDefault(code, code),
                budget.getPeriod(), budget.getThreshold(), alert.getAmount(),
                budget.getCurrency().getCode(), alert.getDate(), alert.isRead());
    }

    /** code -> name in the user's language. */
    private Map<String, String> categoryNames(User user) {
        Map<String, String> names = new HashMap<>();
        for (CategoryTranslation t : translationRepository.findAllForLanguage(user.getLanguage().getId())) {
            names.put(t.getCategory().getCode(), t.getName());
        }
        return names;
    }
}
