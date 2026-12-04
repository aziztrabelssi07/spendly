package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.SavingsDepositRequest;
import com.spendly.spendlyapi.dto.SavingsGoalDetailResponse;
import com.spendly.spendlyapi.dto.SavingsGoalRequest;
import com.spendly.spendlyapi.dto.SavingsGoalResponse;
import com.spendly.spendlyapi.dto.SavingsMovementResponse;
import com.spendly.spendlyapi.dto.SavingsOverviewResponse;
import com.spendly.spendlyapi.dto.SavingsRateResponse;
import com.spendly.spendlyapi.dto.SavingsSuggestionResponse;
import com.spendly.spendlyapi.entity.Budget;
import com.spendly.spendlyapi.entity.ExpenseStatus;
import com.spendly.spendlyapi.entity.SavingsDeposit;
import com.spendly.spendlyapi.entity.SavingsGoal;
import com.spendly.spendlyapi.entity.SavingsMovementType;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.BudgetRepository;
import com.spendly.spendlyapi.repository.ExpenseRepository;
import com.spendly.spendlyapi.repository.SavingsDepositRepository;
import com.spendly.spendlyapi.repository.SavingsGoalRepository;
import com.spendly.spendlyapi.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Manual savings goals, their deposit history and a simple suggestion from unused budget. */
@Service
@RequiredArgsConstructor
public class SavingsService {

    private static final int SUGGESTION_PERCENT = 10;
    private static final BigDecimal SUGGESTION_RATE = BigDecimal.valueOf(0.10);
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final SavingsGoalRepository savingsGoalRepository;
    private final SavingsDepositRepository savingsDepositRepository;
    private final BudgetRepository budgetRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    @Transactional
    public SavingsGoalResponse create(Long userId, SavingsGoalRequest request) {
        User user = user(userId);
        String name = name(request.name());
        BigDecimal target = scale(request.targetAmount());
        SavingsGoal goal = savingsGoalRepository.save(
                new SavingsGoal(user, name, user.getCurrency(), target, request.deadline()));
        return toResponse(goal, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public SavingsOverviewResponse overview(Long userId) {
        User user = user(userId);
        LocalDate today = LocalDate.now();
        List<SavingsGoalResponse> goals = savingsGoalRepository
                .findByUserIdOrderByCreatedAtDescIdDesc(userId)
                .stream()
                .map(goal -> toResponse(goal, today))
                .toList();
        return new SavingsOverviewResponse(goals, suggestion(user, today), savingsRate(user, today));
    }

    /** One goal plus every deposit and withdrawal, newest first. */
    @Transactional(readOnly = true)
    public SavingsGoalDetailResponse detail(Long userId, Long goalId) {
        SavingsGoal goal = goal(userId, goalId);
        List<SavingsMovementResponse> movements = savingsDepositRepository
                .findByGoalIdOrderByCreatedAtDescIdDesc(goalId)
                .stream()
                .map(this::toMovement)
                .toList();
        return new SavingsGoalDetailResponse(toResponse(goal, LocalDate.now()), movements);
    }

    @Transactional
    public SavingsGoalResponse deposit(Long userId, Long goalId, SavingsDepositRequest request) {
        SavingsGoal goal = goal(userId, goalId);
        BigDecimal amount = scale(request.amount());
        goal.deposit(amount);
        savingsGoalRepository.save(goal);
        record(goal, amount, SavingsMovementType.DEPOSIT, request.note());
        return toResponse(goal, LocalDate.now());
    }

    /** Takes money back out of a goal. Cannot take more than the goal currently holds. */
    @Transactional
    public SavingsGoalResponse withdraw(Long userId, Long goalId, SavingsDepositRequest request) {
        SavingsGoal goal = goal(userId, goalId);
        BigDecimal amount = scale(request.amount());
        if (!goal.canWithdraw(amount)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You cannot withdraw more than this goal holds");
        }
        goal.withdraw(amount);
        savingsGoalRepository.save(goal);
        record(goal, amount, SavingsMovementType.WITHDRAW, request.note());
        return toResponse(goal, LocalDate.now());
    }

    /** Renames the goal or changes its target and deadline. Already saved money is kept as it is. */
    @Transactional
    public SavingsGoalResponse update(Long userId, Long goalId, SavingsGoalRequest request) {
        SavingsGoal goal = goal(userId, goalId);
        String name = name(request.name());
        BigDecimal target = scale(request.targetAmount());
        goal.update(name, target, request.deadline());
        return toResponse(savingsGoalRepository.save(goal), LocalDate.now());
    }

    @Transactional
    public void delete(Long userId, Long goalId) {
        SavingsGoal goal = goal(userId, goalId);
        savingsGoalRepository.delete(goal);
    }

    private void record(SavingsGoal goal, BigDecimal amount, SavingsMovementType type, String note) {
        String cleanNote = note == null ? null : note.strip();
        if (cleanNote != null && cleanNote.isEmpty()) cleanNote = null;
        savingsDepositRepository.save(new SavingsDeposit(goal, amount, type, cleanNote));
    }

    /**
     * Suggests 10% of what is still available in the current budget windows, using only the user's
     * default currency. A user with no budgets, or already over budget, gets zero.
     */
    private SavingsSuggestionResponse suggestion(User user, LocalDate today) {
        BigDecimal unused = BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);

        if (user.getCurrency() != null && user.getCurrency().getId() != null) {
            for (Budget budget : budgetRepository.findByUserIdOrderByCategoryIdAscPeriodAsc(user.getId())) {
                if (budget.getCurrency() == null
                        || !budget.getCurrency().getId().equals(user.getCurrency().getId())) {
                    continue;
                }
                LocalDate start = budget.getPeriod().start(today);
                LocalDate end = budget.getPeriod().end(start);
                if (today.isBefore(start) || today.isAfter(end)) continue;

                BigDecimal spent = expenseRepository.sumSpent(
                        user.getId(), ExpenseStatus.VALIDATED,
                        budget.getCategory().getId(), budget.getCurrency().getId(), start, end);
                BigDecimal left = budget.getThreshold().subtract(spent == null ? BigDecimal.ZERO : spent);
                if (left.signum() > 0) unused = unused.add(left);
            }
        }

        BigDecimal amount = unused.multiply(SUGGESTION_RATE).setScale(3, RoundingMode.HALF_UP);
        String currencyCode = user.getCurrency() == null ? "" : user.getCurrency().getCode();
        return new SavingsSuggestionResponse(unused, amount, currencyCode, SUGGESTION_PERCENT);
    }

    /**
     * Savings rate: net deposits this month divided by validated spending this month. Withdrawals
     * are subtracted, and a negative net counts as zero (you did not save anything this month).
     * The previous month gives the trend. Only the default currency is used, like budgets.
     */
    private SavingsRateResponse savingsRate(User user, LocalDate today) {
        String code = user.getCurrency() == null ? "" : user.getCurrency().getCode();
        LocalDate thisStart = today.withDayOfMonth(1);
        LocalDate thisEnd = thisStart.plusMonths(1).minusDays(1);
        LocalDate previousStart = thisStart.minusMonths(1);
        LocalDate previousEnd = thisStart.minusDays(1);

        BigDecimal savedThisMonth = netSaved(user.getId(), thisStart, thisEnd);
        BigDecimal spentThisMonth = spent(user.getId(), code, thisStart, thisEnd);
        int percent = ratePercent(savedThisMonth, spentThisMonth);

        BigDecimal savedPrevious = netSaved(user.getId(), previousStart, previousEnd);
        BigDecimal spentPrevious = spent(user.getId(), code, previousStart, previousEnd);
        int previousPercent = ratePercent(savedPrevious, spentPrevious);

        return new SavingsRateResponse(
                savedThisMonth, spentThisMonth, percent, previousPercent, code);
    }

    private BigDecimal netSaved(Long userId, LocalDate from, LocalDate to) {
        BigDecimal deposits = savingsDepositRepository.sumByType(
                userId, SavingsMovementType.DEPOSIT, from.atStartOfDay(), to.plusDays(1).atStartOfDay());
        BigDecimal withdrawals = savingsDepositRepository.sumByType(
                userId, SavingsMovementType.WITHDRAW, from.atStartOfDay(), to.plusDays(1).atStartOfDay());
        BigDecimal net = nz(deposits).subtract(nz(withdrawals));
        return net.signum() < 0 ? BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP) : net;
    }

    private BigDecimal spent(Long userId, String currencyCode, LocalDate from, LocalDate to) {
        if (currencyCode == null || currencyCode.isBlank()) return BigDecimal.ZERO;
        return nz(expenseRepository.sumTotal(userId, ExpenseStatus.VALIDATED, currencyCode, from, to));
    }

    private int ratePercent(BigDecimal saved, BigDecimal spent) {
        if (spent.signum() <= 0) return 0;
        return saved.multiply(HUNDRED).divide(spent, 0, RoundingMode.HALF_UP).intValue();
    }

    private User user(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private SavingsGoal goal(Long userId, Long goalId) {
        return savingsGoalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Savings goal not found"));
    }

    private String name(String rawName) {
        String name = rawName == null ? "" : rawName.strip();
        if (name.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Goal name is required");
        }
        return name;
    }

    private BigDecimal scale(BigDecimal amount) {
        return amount.setScale(3, RoundingMode.HALF_UP);
    }

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP) : value;
    }

    private SavingsGoalResponse toResponse(SavingsGoal goal, LocalDate today) {
        LocalDate deadline = goal.getDeadline();
        BigDecimal monthlyTarget = null;
        Boolean onTrack = null;
        BigDecimal behindAmount = null;

        if (deadline != null) {
            long monthsLeft = ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(deadline));
            if (monthsLeft < 1) monthsLeft = 1;
            monthlyTarget = goal.remaining()
                    .divide(BigDecimal.valueOf(monthsLeft), 3, RoundingMode.HALF_UP);

            BigDecimal expected = expectedAmount(goal, today);
            BigDecimal behind = expected.subtract(goal.getSavedAmount());
            onTrack = behind.signum() <= 0 || "COMPLETED".equals(goal.status());
            behindAmount = behind.signum() <= 0
                    ? BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP)
                    : behind.setScale(3, RoundingMode.HALF_UP);
        }

        return new SavingsGoalResponse(
                goal.getId(),
                goal.getName(),
                goal.getTargetAmount(),
                goal.getSavedAmount(),
                goal.remaining(),
                goal.progressPercent(),
                goal.status(),
                goal.getCurrency().getCode(),
                goal.getCreatedAt(),
                deadline,
                monthlyTarget,
                onTrack,
                behindAmount
        );
    }

    /**
     * Where the goal should be today if saving were spread evenly from its creation to its
     * deadline. Before the deadline this grows linearly; on or after it, the whole target is due.
     */
    private BigDecimal expectedAmount(SavingsGoal goal, LocalDate today) {
        LocalDate start = goal.getCreatedAt();
        LocalDate deadline = goal.getDeadline();
        if (start == null || deadline == null) return BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);

        long totalDays = ChronoUnit.DAYS.between(start, deadline);
        if (totalDays <= 0) return goal.getTargetAmount();

        long elapsedDays = ChronoUnit.DAYS.between(start, today);
        if (elapsedDays <= 0) return BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
        if (elapsedDays >= totalDays) return goal.getTargetAmount();

        return goal.getTargetAmount()
                .multiply(BigDecimal.valueOf(elapsedDays))
                .divide(BigDecimal.valueOf(totalDays), 3, RoundingMode.HALF_UP);
    }

    private SavingsMovementResponse toMovement(SavingsDeposit deposit) {
        return new SavingsMovementResponse(
                deposit.getId(),
                deposit.getAmount(),
                deposit.getType().name(),
                deposit.getNote(),
                deposit.getCreatedAt()
        );
    }
}
