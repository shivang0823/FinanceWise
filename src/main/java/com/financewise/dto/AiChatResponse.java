package com.financewise.dto;

import java.util.List;

/**
 * Response payload for the interactive AI chat endpoint, including which Java tools,
 * RAG guideline sections, and response source ("AI" vs "FALLBACK") produced the answer.
 */
public record AiChatResponse(
        String message,
        String reply,
        String model,
        List<String> toolsUsed,
        List<String> guidelinesUsed,
        String source
) {
}
