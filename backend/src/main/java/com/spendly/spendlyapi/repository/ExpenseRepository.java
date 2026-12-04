package com.spendly.spendlyapi.repository;

import com.spendly.spendlyapi.entity.Expense;
import com.spendly.spendlyapi.entity.ExpenseStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    Optional<Expense> findByTicketIdAndUserId(Long ticketId, Long userId);
    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    /** X-01: the history, newest first. Currency and category are loaded in the same query. */
    @EntityGraph(attributePaths = {"currency", "category"})
    List<Expense> findByUserIdAndStatusOrderByDateDescIdDesc(Long userId, ExpenseStatus status);

    /** Currencies the user has validated expenses in, for a period (ST-01). */
    @Query("select distinct e.currency.code from Expense e "
            + "where e.user.id = :userId and e.status = :status "
            + "and e.date between :from and :to order by e.currency.code")
    List<String> findCurrencyCodes(@Param("userId") Long userId, @Param("status") ExpenseStatus status,
                                   @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** ST-02: sum per category for one currency. Totals in different currencies are never mixed. */
    @Query("select new com.spendly.spendlyapi.repository.CategoryTotal(c.code, sum(e.totalAmount)) "
            + "from Expense e left join e.category c "
            + "where e.user.id = :userId and e.status = :status and e.currency.code = :currency "
            + "and e.date between :from and :to "
            + "group by c.code")
    List<CategoryTotal> sumByCategory(@Param("userId") Long userId, @Param("status") ExpenseStatus status,
                                      @Param("currency") String currency,
                                      @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select count(e) from Expense e "
            + "where e.user.id = :userId and e.status = :status and e.currency.code = :currency "
            + "and e.date between :from and :to")
    long countInPeriod(@Param("userId") Long userId, @Param("status") ExpenseStatus status,
                       @Param("currency") String currency,
                       @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * B-02: what a budget has used. Validated expenses only, one category, one currency, one
     * period. Null when there is nothing yet (the service turns it into zero).
     */
    @Query("select sum(e.totalAmount) from Expense e "
            + "where e.user.id = :userId and e.status = :status "
            + "and e.category.id = :categoryId and e.currency.id = :currencyId "
            + "and e.date between :from and :to")
    BigDecimal sumSpent(@Param("userId") Long userId, @Param("status") ExpenseStatus status,
                        @Param("categoryId") Long categoryId, @Param("currencyId") Long currencyId,
                        @Param("from") LocalDate from, @Param("to") LocalDate to);

    /**
     * All validated spending in one currency for a period, across every category. Used by the
     * savings rate. Null when there is nothing yet (the service turns it into zero).
     */
    @Query("select sum(e.totalAmount) from Expense e "
            + "where e.user.id = :userId and e.status = :status and e.currency.code = :currency "
            + "and e.date between :from and :to")
    BigDecimal sumTotal(@Param("userId") Long userId, @Param("status") ExpenseStatus status,
                        @Param("currency") String currency,
                        @Param("from") LocalDate from, @Param("to") LocalDate to);
}
