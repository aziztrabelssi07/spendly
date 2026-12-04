package com.spendly.spendlyapi.dto;

import java.util.List;

/** The savings screen data: goals, the budget suggestion and this month's savings rate. */
public record SavingsOverviewResponse(
        List<SavingsGoalResponse> goals,
        SavingsSuggestionResponse suggestion,
        SavingsRateResponse rate
) {}
