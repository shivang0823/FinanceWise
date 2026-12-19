package com.financewise.dto;

import java.util.List;

/**
 * Response payload for the interactive AI chat endpoint, including which Java tools
 * and RAG guideline sections were used to ground the answer.
 */
public record AiChatResponse(
        String message,
        String reply,
        String model,
        List<String> toolsUsed,
        List<String> guidelinesUsed
) {
}
