package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.AlertType;
import com.spendly.spendlyapi.entity.BudgetAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface BudgetAlertRepository extends JpaRepository<BudgetAlert, Long> {

    boolean existsByBudgetIdAndTypeAndPeriodStart(Long budgetId, AlertType type, LocalDate periodStart);
}
