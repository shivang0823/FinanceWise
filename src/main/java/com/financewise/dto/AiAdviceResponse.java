package com.financewise.dto;

import java.util.List;

/**
 * Structured AI financial health audit returned by {@code POST /api/ai/analyze}.
 */
public record AiAdviceResponse(
        int healthScore,            // 0 to 100
        String healthStatus,        // e.g. "Needs Attention", "Fair", "Good", "Strong"
        String summary,             // 2-3 sentence overview of the user's current finances
        List<String> strengths,     // 1-3 positive points (or encouragement if no data yet)
        List<String> actionSteps,   // 3 concrete, actionable steps tailored to their saved data
        String goalTip,             // Specific tip referencing their savings goal(s)
        String currency,            // User's preferredCurrency (e.g., INR / USD)
        boolean hasSavedData,       // false if user has 0 budget plans AND 0 savings goals
        String source               // "AI", "FALLBACK", or "GUIDE" (onboarding without saved data)
) {
}
