package com.financewise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CurrencyUpdateRequest(
        @NotBlank(message = "Currency is required.")
        @Pattern(regexp = "^(USD|EUR|GBP|INR)$", message = "Currency must be USD, EUR, GBP, or INR.")
        String currency
) {
}
