package com.financewise.dto;

import com.financewise.entity.BudgetStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BudgetPlanResponse(
        Long id,
        String planName,
        String currency,
        BigDecimal income,
        BigDecimal rent,
        BigDecimal food,
        BigDecimal transport,
        BigDecimal entertainment,
        BigDecimal other,
        BigDecimal totalExpenses,
        BigDecimal remainingSavings,
        BigDecimal savingsPercent,
        BudgetStatus status,
        LocalDateTime createdAt
) {
}
