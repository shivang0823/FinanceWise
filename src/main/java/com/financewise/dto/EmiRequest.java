package com.financewise.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record EmiRequest(
        @NotNull(message = "Principal amount is required.")
        @DecimalMin(value = "0.01", message = "Principal amount must be greater than 0.")
        BigDecimal principal,

        @NotNull(message = "Annual interest rate is required.")
        @DecimalMin(value = "0.01", message = "Annual interest rate must be greater than 0.")
        BigDecimal annualRate,

        @NotNull(message = "Loan tenure in years is required.")
        @DecimalMin(value = "0.01", message = "Loan tenure must be greater than 0.")
        BigDecimal years
) {
}
