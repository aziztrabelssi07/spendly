package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.Budget;
import com.spendly.spendlyapi.entity.BudgetPeriod;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    @EntityGraph(attributePaths = {"category", "currency"})
    List<Budget> findByUserIdOrderByCategoryIdAscPeriodAsc(Long userId);

    /** The budgets a validated expense can count against (same user, category and currency). */
    @EntityGraph(attributePaths = {"category", "currency"})
    List<Budget> findByUserIdAndCategoryIdAndCurrencyId(Long userId, Long categoryId, Long currencyId);

    boolean existsByUserIdAndCategoryIdAndPeriod(Long userId, Long categoryId, BudgetPeriod period);
}
