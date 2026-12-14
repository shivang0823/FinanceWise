package com.financewise.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContactRequest(
        @NotBlank(message = "Please enter your full name (at least 3 characters).")
        @Size(min = 3, max = 100, message = "Please enter your full name (at least 3 characters).")
        String name,

        @NotBlank(message = "Please enter a valid email address (e.g. name@example.com).")
        @Email(message = "Please enter a valid email address (e.g. name@example.com).")
        @Size(max = 150, message = "Email address is too long.")
        String email,

        @Pattern(regexp = "^$|^\\+?[0-9\\s\\-()]{7,15}$", message = "Phone number must contain only digits and be 7-15 characters long.")
        String phone,

        @NotBlank(message = "Please enter a subject (at least 4 characters).")
        @Size(min = 4, max = 150, message = "Please enter a subject (at least 4 characters).")
        String subject,

        @NotBlank(message = "Please enter a message (at least 20 characters).")
        @Size(min = 20, max = 2000, message = "Please enter a message (at least 20 characters).")
        String message
) {
}
