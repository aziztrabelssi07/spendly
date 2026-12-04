package com.spendly.spendlyapi.controller;

import com.spendly.spendlyapi.dto.SavingsDepositRequest;
import com.spendly.spendlyapi.dto.SavingsGoalDetailResponse;
import com.spendly.spendlyapi.dto.SavingsGoalRequest;
import com.spendly.spendlyapi.dto.SavingsGoalResponse;
import com.spendly.spendlyapi.dto.SavingsOverviewResponse;
import com.spendly.spendlyapi.service.SavingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/savings-goals")
@RequiredArgsConstructor
public class SavingsController {

    private final SavingsService savingsService;

    /** Goals plus the optional "save from unused budget" suggestion. */
    @GetMapping
    public SavingsOverviewResponse overview(@AuthenticationPrincipal Jwt jwt) {
        return savingsService.overview(userId(jwt));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SavingsGoalResponse create(@AuthenticationPrincipal Jwt jwt,
                                      @Valid @RequestBody SavingsGoalRequest request) {
        return savingsService.create(userId(jwt), request);
    }

    /** One goal plus every deposit and withdrawal. */
    @GetMapping("/{id}")
    public SavingsGoalDetailResponse detail(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return savingsService.detail(userId(jwt), id);
    }

    /** Adds money to the goal. This is app-side tracking only, never a bank transfer. */
    @PostMapping("/{id}/deposit")
    public SavingsGoalResponse deposit(@AuthenticationPrincipal Jwt jwt,
                                       @PathVariable Long id,
                                       @Valid @RequestBody SavingsDepositRequest request) {
        return savingsService.deposit(userId(jwt), id, request);
    }

    /** Takes money back out of the goal, for example to undo a typo. */
    @PostMapping("/{id}/withdraw")
    public SavingsGoalResponse withdraw(@AuthenticationPrincipal Jwt jwt,
                                        @PathVariable Long id,
                                        @Valid @RequestBody SavingsDepositRequest request) {
        return savingsService.withdraw(userId(jwt), id, request);
    }

    /** Renames a goal or changes its target; the saved amount stays. */
    @PutMapping("/{id}")
    public SavingsGoalResponse update(@AuthenticationPrincipal Jwt jwt,
                                      @PathVariable Long id,
                                      @Valid @RequestBody SavingsGoalRequest request) {
        return savingsService.update(userId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        savingsService.delete(userId(jwt), id);
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
