package com.financewise.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record BudgetCalculateRequest(
        @Size(max = 120, message = "Plan name must be at most 120 characters.")
        String planName,

        @Pattern(regexp = "^(USD|EUR|GBP|INR)$", message = "Currency must be USD, EUR, GBP, or INR.")
        String currency,

        @NotNull(message = "Monthly income is required and must be greater than 0.")
        @DecimalMin(value = "0.01", message = "Monthly income must be greater than 0.")
        BigDecimal income,

        @DecimalMin(value = "0.0", message = "Rent expense cannot be negative.")
        BigDecimal rent,

        @DecimalMin(value = "0.0", message = "Food expense cannot be negative.")
        BigDecimal food,

        @DecimalMin(value = "0.0", message = "Transport expense cannot be negative.")
        BigDecimal transport,

        @DecimalMin(value = "0.0", message = "Entertainment expense cannot be negative.")
        BigDecimal entertainment,

        @DecimalMin(value = "0.0", message = "Other expenses cannot be negative.")
        BigDecimal other
) {
}
