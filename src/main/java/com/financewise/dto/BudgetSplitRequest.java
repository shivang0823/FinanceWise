package com.financewise.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record BudgetSplitRequest(
        @NotNull(message = "Monthly net income is required.")
        @DecimalMin(value = "0.01", message = "Monthly net income must be greater than 0.")
        BigDecimal income
) {
}
