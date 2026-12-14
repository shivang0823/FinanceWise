package com.financewise.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SavingsCalculateRequest(
        @NotBlank(message = "Goal name is required.")
        @Size(max = 120, message = "Goal name must be at most 120 characters.")
        String goalName,

        @Pattern(regexp = "^(USD|EUR|GBP|INR)$", message = "Currency must be USD, EUR, GBP, or INR.")
        String currency,

        @NotNull(message = "Goal amount is required.")
        @DecimalMin(value = "0.01", message = "Goal amount must be greater than 0.")
        BigDecimal goalAmount,

        @NotNull(message = "Monthly saving amount is required.")
        @DecimalMin(value = "0.01", message = "Monthly saving amount must be greater than 0.")
        BigDecimal monthlySaving
) {
}
