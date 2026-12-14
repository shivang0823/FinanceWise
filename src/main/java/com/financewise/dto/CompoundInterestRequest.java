package com.financewise.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CompoundInterestRequest(
        @NotNull(message = "Principal amount is required.")
        @DecimalMin(value = "0.01", message = "Principal amount must be greater than 0.")
        BigDecimal principal,

        @NotNull(message = "Annual interest rate is required.")
        @DecimalMin(value = "0.01", message = "Annual interest rate must be greater than 0.")
        BigDecimal annualRate,

        @NotNull(message = "Time period is required.")
        @DecimalMin(value = "0.01", message = "Time period must be greater than 0.")
        BigDecimal years,

        @NotNull(message = "Compounding frequency is required.")
        @Min(value = 1, message = "Compounding frequency must be at least 1.")
        Integer frequency
) {
}
