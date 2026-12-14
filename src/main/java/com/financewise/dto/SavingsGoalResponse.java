package com.financewise.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record SavingsGoalResponse(
        Long id,
        String goalName,
        String currency,
        BigDecimal goalAmount,
        BigDecimal monthlySaving,
        BigDecimal savedAmount,
        Integer monthsRequired,
        LocalDate estimatedCompletionDate,
        BigDecimal progressPercent,
        LocalDateTime createdAt
) {
}
