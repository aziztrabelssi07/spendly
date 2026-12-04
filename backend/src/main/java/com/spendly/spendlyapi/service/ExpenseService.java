package com.spendly.spendlyapi.service;

import com.spendly.spendlyapi.dto.AlertResponse;
import com.spendly.spendlyapi.dto.ExpenseFilter;
import com.spendly.spendlyapi.dto.ExpenseRequest;
import com.spendly.spendlyapi.dto.ExpenseResponse;
import com.spendly.spendlyapi.dto.ExpenseSummaryResponse;
import com.spendly.spendlyapi.dto.ExtractionResult;
import com.spendly.spendlyapi.entity.Category;
import com.spendly.spendlyapi.entity.CategoryTranslation;
import com.spendly.spendlyapi.entity.Currency;
import com.spendly.spendlyapi.entity.Expense;
import com.spendly.spendlyapi.entity.ExpenseStatus;
import com.spendly.spendlyapi.entity.TicketStatus;
import com.spendly.spendlyapi.entity.Ticket;
import com.spendly.spendlyapi.entity.User;
import com.spendly.spendlyapi.repository.CategoryRepository;
import com.spendly.spendlyapi.repository.CategoryTranslationRepository;
import com.spendly.spendlyapi.repository.CurrencyRepository;
import com.spendly.spendlyapi.repository.ExpenseRepository;
import com.spendly.spendlyapi.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999");
    private static final String OTHER = "OTHER";

    private final ExpenseRepository expenseRepository;
    private final TicketRepository ticketRepository;
    private final CurrencyRepository currencyRepository;
    private final CategoryRepository categoryRepository;
    private final CategoryTranslationRepository categoryTranslationRepository;
    private final StorageService storageService;
    private final BudgetService budgetService;

    /** Saves the extracted expense AND marks the ticket DONE in one transaction. */
    @Transactional
    public void saveExtraction(Long ticketId, ExtractionResult result) {
        Ticket ticket = ticketRepository.findById(ticketId).orElseThrow();
        User user = ticket.getUser();

        // E-06: the currency read on the ticket, or the user's default currency when there is none
        Currency currency = findActiveCurrency(result.currency()).orElseGet(user::getCurrency);
        // E-04: the category chosen by the AI; an unknown or missing one becomes OTHER
        Category category = findCategory(result.category()).orElseGet(this::otherCategory);

        Expense expense = new Expense(user, ticket);
        expense.fill(clip(result.merchant(), 255), parseDate(result.date()),
                amount(result.totalAmount()), amount(result.taxAmount()), currency, category);

        if (result.items() != null) {
            for (ExtractionResult.Item item : result.items()) {
                String name = clip(item.name(), 255);
                if (name == null) continue;
                int quantity = (item.quantity() == null || item.quantity() < 1) ? 1 : item.quantity();
                expense.addItem(name, quantity, amount(item.price()));
            }
        }
        expense.checkConsistency();                     // V-03
        expenseRepository.save(expense);
        ticket.markDone();
    }

    @Transactional(readOnly = true)
    public ExpenseResponse getByTicket(Long userId, Long ticketId) {
        return expenseRepository.findByTicketIdAndUserId(ticketId, userId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No expense for this ticket"));
    }

    /**
     * E-07: when the analysis failed, the user can still type the expense by hand. This gives the
     * ticket an empty PENDING expense (the user's currency, category "other") to fill in on the
     * review screen. If the ticket already has its expense, that one is returned.
     */
    @Transactional
    public ExpenseResponse createManual(Long userId, Long ticketId) {
        Ticket ticket = ticketRepository.findByIdAndUserId(ticketId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));
        Optional<Expense> existing = expenseRepository.findByTicketIdAndUserId(ticketId, userId);
        if (existing.isPresent()) return toResponse(existing.get());
        if (ticket.getExtractionStatus() != TicketStatus.FAILED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An expense can only be entered by hand when the analysis failed");
        }
        User user = ticket.getUser();
        Expense expense = new Expense(user, ticket);
        expense.fill(null, null, null, null, user.getCurrency(), otherCategory());
        expenseRepository.save(expense);
        ticket.markDone();                     // the user took over: a later retry must not add a second expense
        return toResponse(expense);
    }

    /**
     * V-01 + V-02 + V-04: saves the user's corrections and validates the expense.
     * Until this is called, the expense stays PENDING and nothing else counts it.
     */
    @Transactional
    public ExpenseResponse validate(Long userId, Long expenseId, ExpenseRequest request) {
        Expense expense = find(userId, expenseId);
        if (expense.getStatus() == ExpenseStatus.VALIDATED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This expense is already validated");
        }
        apply(expense, request);
        expense.validate();
        return withAlerts(expense);
    }

    /**
     * X-01 + X-03: the validated expenses, newest first, narrowed by whatever the user filled in.
     * Pending ones are not "created" yet (V-04).
     */
    @Transactional(readOnly = true)
    public List<ExpenseSummaryResponse> list(Long userId, ExpenseFilter filter) {
        if (!filter.isConsistent()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The start must not be after the end, and the minimum must not be above the maximum");
        }
        List<Expense> expenses = expenseRepository
                .findByUserIdAndStatusOrderByDateDescIdDesc(userId, ExpenseStatus.VALIDATED);
        if (expenses.isEmpty()) return List.of();
        Map<String, String> names = categoryNames(expenses.get(0).getUser().getLanguage().getId());
        return expenses.stream()
                .map(e -> ExpenseSummaryResponse.from(e,
                        e.getCategory() == null ? null : names.getOrDefault(e.getCategory().getCode(), e.getCategory().getCode())))
                .filter(e -> filter.matches(e.merchant(), e.categoryCode(), e.categoryName(), e.date(), e.totalAmount()))
                .toList();
    }

    /** X-02: one expense with its items and taxes. */
    @Transactional(readOnly = true)
    public ExpenseResponse get(Long userId, Long expenseId) {
        return toResponse(find(userId, expenseId));
    }

    /** X-04: edits an expense that is already validated. It stays validated. */
    @Transactional
    public ExpenseResponse update(Long userId, Long expenseId, ExpenseRequest request) {
        Expense expense = find(userId, expenseId);
        if (expense.getStatus() != ExpenseStatus.VALIDATED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Review and validate this expense first");
        }
        apply(expense, request);
        return withAlerts(expense);
    }

    /**
     * X-05: deletes the expense together with its ticket and image files, so nothing
     * is left behind (the ticket would otherwise stay in the list with no expense).
     */
    @Transactional
    public void delete(Long userId, Long expenseId) {
        Expense expense = find(userId, expenseId);
        Ticket ticket = expense.getTicket();
        List<String> files = ticket == null ? List.of()
                : ticket.getImages().stream().map(i -> i.getFilePath()).toList();

        expenseRepository.delete(expense);
        expenseRepository.flush();                 // the expense points at the ticket: it goes first
        if (ticket != null) ticketRepository.delete(ticket);

        // Files are removed only once the database commit succeeded
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        files.forEach(storageService::deleteQuietly);
                    }
                });
    }

    private Expense find(Long userId, Long expenseId) {
        return expenseRepository.findByIdAndUserId(expenseId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));
    }

    /** Copies the user's values onto the expense (V-01, V-02, V-03, E-06). Shared by validate and edit. */
    private void apply(Expense expense, ExpenseRequest request) {
        User user = expense.getUser();

        Currency currency;
        if (request.currencyCode() == null || request.currencyCode().isBlank()) {
            currency = user.getCurrency();                                     // E-06
        } else {
            currency = findActiveCurrency(request.currencyCode())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Unknown or inactive currency"));
        }

        Category category;
        if (request.categoryCode() == null || request.categoryCode().isBlank()) {
            category = expense.getCategory() != null ? expense.getCategory() : otherCategory();
        } else {
            category = findCategory(request.categoryCode())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Unknown category"));
        }

        // V-02 is checked BEFORE touching the entity: a refused request must leave it unchanged
        if (request.totalAmount() == null || request.date() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "An expense needs a total and a date");
        }

        expense.fill(clip(request.merchant(), 255), request.date(),
                amount(request.totalAmount()), amount(request.taxAmount()), currency, category);
        expense.clearItems();
        for (ExpenseRequest.Item item : request.items()) {
            expense.addItem(item.name().strip(), item.quantity(), amount(item.price()));
        }
        expense.checkConsistency();                                            // V-03: a warning, never a block

        if (!expense.hasMinimumData()) {                                       // total too large to store
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "An expense needs a total and a date");
        }
    }

    /** The saved expense, plus the budget alerts this save has just raised (B-03). */
    private ExpenseResponse withAlerts(Expense expense) {
        List<AlertResponse> alerts = budgetService.checkAfterSave(expense);
        return toResponse(expense).withAlerts(alerts);
    }

    private ExpenseResponse toResponse(Expense expense) {
        return ExpenseResponse.from(expense, categoryName(expense));
    }

    /** The category name in the owner's language (falls back to the code). */
    private String categoryName(Expense expense) {
        Category category = expense.getCategory();
        if (category == null) return null;
        Long languageId = expense.getUser().getLanguage().getId();
        return categoryTranslationRepository
                .findByCategoryIdAndLanguageId(category.getId(), languageId)
                .map(CategoryTranslation::getName)
                .orElse(category.getCode());
    }

    /** code -> name in the given language, loaded once for a whole list. */
    private Map<String, String> categoryNames(Long languageId) {
        Map<String, String> names = new HashMap<>();
        for (CategoryTranslation t : categoryTranslationRepository.findAllForLanguage(languageId)) {
            names.put(t.getCategory().getCode(), t.getName());
        }
        return names;
    }

    private Optional<Currency> findActiveCurrency(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        return currencyRepository.findByCodeIgnoreCase(code.strip()).filter(Currency::isActive);
    }

    private Optional<Category> findCategory(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        return categoryRepository.findByCode(code.strip().toUpperCase(Locale.ROOT));
    }

    private Category otherCategory() {
        return categoryRepository.findByCode(OTHER).orElseThrow();
    }

    // The AI output is untrusted: clean it before it touches the database.
    private static String clip(String s, int max) {
        if (s == null || s.isBlank()) return null;
        String t = s.strip();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static LocalDate parseDate(String s) {
        if (s == null) return null;
        try {
            return LocalDate.parse(s.strip());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static BigDecimal amount(BigDecimal v) {
        if (v == null || v.abs().compareTo(MAX_AMOUNT) >= 0) return null;
        return v.setScale(3, RoundingMode.HALF_UP);
    }
}
