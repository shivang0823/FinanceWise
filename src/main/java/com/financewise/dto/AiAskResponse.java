package com.financewise.dto;

/**
 * Response payload for the baseline AI Q&A endpoint, including source transparency.
 */
public record AiAskResponse(
        String answer,
        String model,
        String source
) {
}
