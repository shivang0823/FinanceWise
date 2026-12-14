package com.financewise.dto;

import java.math.BigDecimal;

public record EmiResponse(
        BigDecimal monthlyEmi,
        BigDecimal totalPayment,
        BigDecimal totalInterest
) {
}
