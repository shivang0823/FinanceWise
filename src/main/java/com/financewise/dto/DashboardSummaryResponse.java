package com.financewise.dto;

import java.math.BigDecimal;

public record DashboardSummaryResponse(
        long totalBudgetPlans,
        long totalSavingsGoals,
        BigDecimal totalTargetSavings,
        BigDecimal totalSavedSoFar,
        BigDecimal averageSavingsRate,
        String latestBudgetStatus
) {
}
