package com.financewise.dto;

import java.math.BigDecimal;

public record BudgetSplitResponse(
        BigDecimal needs,
        BigDecimal wants,
        BigDecimal savings
) {
}
