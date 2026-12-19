package com.financewise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for the interactive tool-calling AI chat endpoint.
 */
public record AiChatRequest(
        @NotBlank(message = "Message is required.")
        @Size(max = 1000, message = "Message must be 1000 characters or fewer.")
        String message
) {
}
