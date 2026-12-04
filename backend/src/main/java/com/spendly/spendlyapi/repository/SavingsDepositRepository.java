package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.SavingsDeposit;
import com.spendly.spendlyapi.entity.SavingsMovementType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface SavingsDepositRepository extends JpaRepository<SavingsDeposit, Long> {

    /** The full history of one goal, newest first. */
    List<SavingsDeposit> findByGoalIdOrderByCreatedAtDescIdDesc(Long goalId);

    /**
     * Sum of one movement type across all goals, for the savings rate. The range is half-open:
     * [from, to).
     */
    @Query("select sum(d.amount) from SavingsDeposit d "
            + "where d.goal.user.id = :userId and d.type = :type "
            + "and d.createdAt >= :from and d.createdAt < :to")
    BigDecimal sumByType(@Param("userId") Long userId, @Param("type") SavingsMovementType type,
                         @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
