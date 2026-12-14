package com.financewise.dto;

import java.math.BigDecimal;

public record InterestResponse(
        BigDecimal interestEarned,
        BigDecimal totalAmount
) {
}
