package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.SavingsGoal;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {

    @EntityGraph(attributePaths = {"currency"})
    List<SavingsGoal> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @EntityGraph(attributePaths = {"currency"})
    Optional<SavingsGoal> findByIdAndUserId(Long id, Long userId);
}
