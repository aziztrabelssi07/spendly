package com.spendly.spendlyapi.dto;

import java.util.List;

/** A goal and its full movement history, for the detail screen. */
public record SavingsGoalDetailResponse(
        SavingsGoalResponse goal,
        List<SavingsMovementResponse> movements
) {}
