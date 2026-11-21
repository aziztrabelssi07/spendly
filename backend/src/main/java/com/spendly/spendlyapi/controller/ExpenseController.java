package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.ExpenseRequest;
import com.spendly.spendlyapi.dto.ExpenseResponse;
import com.spendly.spendlyapi.dto.ExpenseSummaryResponse;
import com.spendly.spendlyapi.service.ExpenseService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ExpenseController {

    private final ExpenseService expenseService;

    @GetMapping("/tickets/{ticketId}/expense")
    public ExpenseResponse byTicket(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        return expenseService.getByTicket(userId(jwt), ticketId);
    }

    /** Saves the user's corrections and validates the expense (PENDING -> VALIDATED). */
    @PostMapping("/expenses/{id}/validate")
    public ExpenseResponse validate(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @Valid @RequestBody ExpenseRequest request) {
        return expenseService.validate(userId(jwt), id, request);
    }

    /** X-01: the validated expenses, newest first. */
    @GetMapping("/expenses")
    public List<ExpenseSummaryResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return expenseService.list(userId(jwt));
    }

    /** X-02: one expense with its items and taxes. */
    @GetMapping("/expenses/{id}")
    public ExpenseResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return expenseService.get(userId(jwt), id);
    }

    /** X-04: edits a validated expense. */
    @PutMapping("/expenses/{id}")
    public ExpenseResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @Valid @RequestBody ExpenseRequest request) {
        return expenseService.update(userId(jwt), id, request);
    }

    /** X-05: deletes the expense (the app asks the user to confirm first). */
    @DeleteMapping("/expenses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        expenseService.delete(userId(jwt), id);
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
