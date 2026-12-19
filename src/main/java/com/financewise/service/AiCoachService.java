package com.financewise.service;

import com.financewise.ai.KnowledgeBaseService;
import com.financewise.ai.UserFinanceTools;
import com.financewise.dto.AiAdviceResponse;
import com.financewise.dto.AiAskResponse;
import com.financewise.dto.AiChatResponse;
import com.financewise.entity.BudgetPlan;
import com.financewise.entity.SavingsGoal;
import com.financewise.entity.User;
import com.financewise.exception.ApiException;
import com.financewise.repository.BudgetPlanRepository;
import com.financewise.repository.SavingsGoalRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Handles AI financial guidance prompts, structured audits, RAG-grounded tool-calling chat,
 * and Resilience4j circuit-breaker fallbacks via Spring AI {@link ChatClient}.
 */
@Service
public class AiCoachService {

    private static final Logger log = LoggerFactory.getLogger(AiCoachService.class);

    public static final String SOURCE_AI = "AI";
    public static final String SOURCE_FALLBACK = "FALLBACK";
    public static final String SOURCE_GUIDE = "GUIDE";
    public static final String FALLBACK_MODEL = "rule-based-fallback";

    private static final int MAX_SNAPSHOT_ITEMS = 5;
    private static final int RAG_TOP_K = 2;
    private static final int FALLBACK_EXCERPT_LIMIT = 360;
    private static final BigDecimal FIFTY_PERCENT = new BigDecimal("0.50");
    private static final BigDecimal THIRTY_PERCENT = new BigDecimal("0.30");
    private static final BigDecimal TWENTY_PERCENT = new BigDecimal("0.20");

    private static final String TOOL_GUIDANCE_SYSTEM_NOTE = """
            You are the FinanceWise AI Financial Coach.
            Always use the provided Java tools to look up the user's saved budget plans or savings goals,
            and to calculate savings timelines or 50/30/20 budget splits instead of guessing numbers.
            Ground your general financial principles in the Reference Finance Guidelines provided in the prompt.
            Keep answers concise, encouraging, and grounded strictly in tool outputs and reference guidelines.
            """;

    private final ChatClient chatClient;
    private final BudgetPlanRepository budgetPlanRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final CalculatorService calculatorService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final String modelName;

    public AiCoachService(
            ChatClient chatClient,
            BudgetPlanRepository budgetPlanRepository,
            SavingsGoalRepository savingsGoalRepository,
            CalculatorService calculatorService,
            KnowledgeBaseService knowledgeBaseService,
            @Value("${spring.ai.openai.chat.options.model:gemini-4-hydrogen}") String modelName
    ) {
        this.chatClient = chatClient;
        this.budgetPlanRepository = budgetPlanRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.calculatorService = calculatorService;
        this.knowledgeBaseService = knowledgeBaseService;
        this.modelName = modelName;
    }

    /**
     * Baseline Q&A endpoint protected by {@code aiServiceBreaker}.
     */
    @CircuitBreaker(name = "aiServiceBreaker", fallbackMethod = "askFallback")
    public AiAskResponse ask(String question) {
        String answer = chatClient.prompt()
                .user(question.trim())
                .call()
                .content();
        if (answer == null || answer.isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service returned an empty answer.");
        }
        return new AiAskResponse(answer.trim(), modelName, SOURCE_AI);
    }

    /**
     * Graceful fallback when Gemini is unavailable or {@code aiServiceBreaker} is OPEN.
     */
    public AiAskResponse askFallback(String question, Throwable ex) {
        log.warn("[AI FALLBACK] ask falling back due to {}: {}", ex.getClass().getSimpleName(), ex.getMessage());
        return new AiAskResponse(
                "The FinanceWise AI assistant is temporarily unavailable. Please try again shortly, "
                        + "or use the Budget Planner, Savings Planner, and Calculators for instant exact results.",
                FALLBACK_MODEL,
                SOURCE_FALLBACK
        );
    }

    /**
     * Interactive AI chat powered by RAG ({@code SimpleVectorStore}) and Spring AI @Tool calling.
     * Protected by {@code aiServiceBreaker} so outages still return RAG-grounded guideline help.
     */
    @Transactional(readOnly = true)
    @CircuitBreaker(name = "aiServiceBreaker", fallbackMethod = "chatFallback")
    public AiChatResponse chat(User user, String message) {
        String trimmedMessage = message.trim();
        List<String> toolsUsed = Collections.synchronizedList(new ArrayList<>());

        // RAG retrieval: pull the top 2 relevant guideline sections for prompt grounding.
        List<Document> matchedGuidelines = knowledgeBaseService.searchGuidelines(trimmedMessage, RAG_TOP_K);
        List<String> guidelinesUsed = knowledgeBaseService.extractSectionTitles(matchedGuidelines);
        String groundedPrompt = buildGroundedChatPrompt(trimmedMessage, matchedGuidelines);

        // Per-request tool holder: tracks every @Tool invocation and enforces user isolation.
        UserFinanceTools tools = new UserFinanceTools(
                user,
                budgetPlanRepository,
                savingsGoalRepository,
                calculatorService,
                toolsUsed
        );

        String reply = chatClient.prompt()
                .system(TOOL_GUIDANCE_SYSTEM_NOTE)
                .user(groundedPrompt)
                .tools(tools)
                .call()
                .content();

        if (reply == null || reply.isBlank()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service returned an empty chat response.");
        }

        return new AiChatResponse(
                trimmedMessage,
                reply.trim(),
                modelName,
                List.copyOf(toolsUsed),
                guidelinesUsed,
                SOURCE_AI
        );
    }

    /**
     * Offline RAG fallback for chat: returns concise guidance directly from the top 2 matched
     * sections of {@code finance-guidelines.md} when Gemini is unreachable or tripped.
     */
    public AiChatResponse chatFallback(User user, String message, Throwable ex) {
        String trimmedMessage = message == null ? "" : message.trim();
        log.warn("[AI FALLBACK] chat falling back for userId={} due to {}",
                user == null ? null : user.getId(), ex.getClass().getSimpleName());

        List<Document> matchedGuidelines = knowledgeBaseService.searchGuidelines(trimmedMessage, RAG_TOP_K);
        List<String> guidelinesUsed = knowledgeBaseService.extractSectionTitles(matchedGuidelines);

        StringBuilder reply = new StringBuilder();
        reply.append("Live AI responses are temporarily unavailable, so here is grounded guidance from the FinanceWise knowledge base:\n");

        if (matchedGuidelines.isEmpty()) {
            reply.append("\n- Review your latest saved budget plan to aim for the 50/30/20 split and automate monthly savings transfers.");
        } else {
            for (Document doc : matchedGuidelines) {
                String section = String.valueOf(doc.getMetadata().getOrDefault("section", "Finance Guideline"));
                String excerpt = summarizeDocument(doc.getText(), section);
                reply.append("\n\n**").append(section).append(":**\n").append(excerpt);
            }
        }

        reply.append("\n\nFor exact numbers on your account, open the Budget Planner, Savings Planner, or Calculators.");

        return new AiChatResponse(
                trimmedMessage,
                reply.toString(),
                FALLBACK_MODEL,
                List.of(),
                guidelinesUsed,
                SOURCE_FALLBACK
        );
    }

    /**
     * Structured personalized financial health audit grounded in the user's saved plans/goals.
     * Short-circuits for brand-new users with zero saved data to avoid unnecessary API calls.
     */
    @Transactional(readOnly = true)
    @CircuitBreaker(name = "aiServiceBreaker", fallbackMethod = "analyzeFinancesFallback")
    public AiAdviceResponse analyzeFinances(User user) {
        String currency = normalizeCurrency(user.getPreferredCurrency());

        List<BudgetPlan> plans = budgetPlanRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        List<SavingsGoal> goals = savingsGoalRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        if (plans.isEmpty() && goals.isEmpty()) {
            return buildOnboardingResponse(currency);
        }

        List<Document> auditGuidelines = knowledgeBaseService.searchGuidelines(
                "50-30-20 budgeting rule emergency fund safe debt ratio savings goals",
                RAG_TOP_K
        );
        String prompt = buildAuditPrompt(currency, plans, goals, auditGuidelines);
        AiAdviceResponse raw = chatClient.prompt()
                .user(prompt)
                .call()
                .entity(AiAdviceResponse.class);

        if (raw == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service returned an empty analysis response.");
        }

        int clampedScore = Math.max(0, Math.min(100, raw.healthScore()));
        String status = (raw.healthStatus() == null || raw.healthStatus().isBlank())
                ? deriveStatus(clampedScore)
                : raw.healthStatus().trim();
        String summary = (raw.summary() == null || raw.summary().isBlank())
                ? "Your saved budget plans and savings goals have been reviewed."
                : raw.summary().trim();
        List<String> strengths = raw.strengths() == null ? List.of() : raw.strengths();
        List<String> actionSteps = raw.actionSteps() == null ? List.of() : raw.actionSteps();
        String goalTip = (raw.goalTip() == null || raw.goalTip().isBlank())
                ? "Keep contributing consistently to shorten your target completion date."
                : raw.goalTip().trim();

        return new AiAdviceResponse(
                clampedScore,
                status,
                summary,
                strengths,
                actionSteps,
                goalTip,
                currency,
                true,
                SOURCE_AI
        );
    }

    /**
     * Deterministic Java {@link BigDecimal} rule-based audit returned when Gemini is unavailable
     * or {@code aiServiceBreaker} is OPEN.
     */
    public AiAdviceResponse analyzeFinancesFallback(User user, Throwable ex) {
        String currency = normalizeCurrency(user == null ? null : user.getPreferredCurrency());
        log.warn("[AI FALLBACK] analyzeFinances falling back for userId={} due to {}",
                user == null ? null : user.getId(), ex.getClass().getSimpleName());

        if (user == null || user.getId() == null) {
            return buildOnboardingResponse(currency);
        }

        List<BudgetPlan> plans = budgetPlanRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        List<SavingsGoal> goals = savingsGoalRepository.findByUserIdOrderByCreatedAtDesc(user.getId());

        if (plans.isEmpty() && goals.isEmpty()) {
            AiAdviceResponse onboarding = buildOnboardingResponse(currency);
            return new AiAdviceResponse(
                    onboarding.healthScore(),
                    onboarding.healthStatus(),
                    onboarding.summary(),
                    onboarding.strengths(),
                    onboarding.actionSteps(),
                    onboarding.goalTip(),
                    currency,
                    false,
                    SOURCE_FALLBACK
            );
        }

        int score = 50;
        List<String> strengths = new ArrayList<>();
        List<String> actionSteps = new ArrayList<>();
        StringBuilder summary = new StringBuilder("Live AI is temporarily unavailable, so this is a rule-based audit of your saved FinanceWise data. ");

        if (!plans.isEmpty()) {
            BudgetPlan latest = plans.get(0);
            BigDecimal income = safeMoney(latest.getIncome());
            BigDecimal expenses = safeMoney(latest.getTotalExpenses());
            BigDecimal remaining = safeMoney(latest.getRemainingSavings());
            BigDecimal savingsPct = latest.getSavingsPercent() == null ? BigDecimal.ZERO : latest.getSavingsPercent();
            String planCurrency = normalizeCurrency(latest.getCurrency());

            score = scoreFromSavingsRate(savingsPct);

            summary.append(String.format(
                    "Your latest budget plan \"%s\" shows %s %s income, %s %s expenses, and %s %s remaining (%s%% savings rate).",
                    latest.getPlanName(),
                    formatMoney(income), planCurrency,
                    formatMoney(expenses), planCurrency,
                    formatMoney(remaining), planCurrency,
                    savingsPct.setScale(1, RoundingMode.HALF_UP).toPlainString()
            ));

            if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                strengths.add("Your latest budget finishes with a positive monthly surplus of "
                        + formatMoney(remaining) + " " + planCurrency + ".");
            }
            if (savingsPct.compareTo(BigDecimal.valueOf(20)) >= 0) {
                strengths.add("Your savings rate meets or exceeds the 20% benchmark from the 50/30/20 rule.");
            }

            BigDecimal targetNeeds = income.multiply(FIFTY_PERCENT).setScale(2, RoundingMode.HALF_UP);
            BigDecimal targetWants = income.multiply(THIRTY_PERCENT).setScale(2, RoundingMode.HALF_UP);
            BigDecimal targetSavings = income.multiply(TWENTY_PERCENT).setScale(2, RoundingMode.HALF_UP);

            actionSteps.add(String.format(
                    "Benchmark \"%s\" against the 50/30/20 rule: Needs %s, Wants %s, Savings %s (%s).",
                    latest.getPlanName(),
                    formatMoney(targetNeeds),
                    formatMoney(targetWants),
                    formatMoney(targetSavings),
                    planCurrency
            ));
            actionSteps.add(remaining.compareTo(BigDecimal.ZERO) < 0
                    ? "Trim flexible wants and recurring subscriptions first to close your monthly deficit."
                    : "Automate your monthly savings transfer right after payday to protect your surplus.");
        } else {
            summary.append("You have ").append(goals.size()).append(" saved savings goal(s), and adding a monthly budget plan will sharpen your score.");
            actionSteps.add("Create a monthly budget plan in the Budget Planner to measure your exact savings rate.");
            actionSteps.add("Aim to keep essential housing and debt payments disciplined so at least 20% can go toward savings.");
        }

        String goalTip;
        if (!goals.isEmpty()) {
            SavingsGoal latestGoal = goals.get(0);
            BigDecimal target = safeMoney(latestGoal.getGoalAmount());
            BigDecimal saved = safeMoney(latestGoal.getSavedAmount());
            BigDecimal remainingGap = target.subtract(saved).max(BigDecimal.ZERO);
            String goalCurrency = normalizeCurrency(latestGoal.getCurrency());

            if (saved.compareTo(BigDecimal.ZERO) > 0) {
                score += 5;
                strengths.add("You have already contributed " + formatMoney(saved) + " " + goalCurrency
                        + " toward \"" + latestGoal.getGoalName() + "\".");
            }
            goalTip = remainingGap.compareTo(BigDecimal.ZERO) == 0
                    ? "Congratulations — \"" + latestGoal.getGoalName() + "\" is fully funded! Consider setting your next milestone."
                    : String.format(
                            "\"%s\" needs %s %s more (est. %d month(s) remaining). Log small extra deposits whenever you have a surplus.",
                            latestGoal.getGoalName(),
                            formatMoney(remainingGap),
                            goalCurrency,
                            latestGoal.getMonthsRequired() == null ? 0 : latestGoal.getMonthsRequired()
                    );
            actionSteps.add("Keep tracking deposits on \"" + latestGoal.getGoalName() + "\" and review progress every 30 days.");
        } else {
            goalTip = "Start with a liquid emergency fund goal covering 1 month of essentials, then build toward 3 to 6 months.";
            actionSteps.add("Add a dedicated savings goal in the Savings Planner to turn your monthly surplus into a clear target date.");
        }

        if (strengths.isEmpty()) {
            strengths.add("Tracking your finances in FinanceWise is a strong foundation for improving your savings rate.");
        }
        while (actionSteps.size() < 3) {
            actionSteps.add("Audit recurring subscriptions and apply a 24-48 hour cooling-off rule to non-essential purchases.");
        }

        int clampedScore = Math.max(0, Math.min(100, score));
        return new AiAdviceResponse(
                clampedScore,
                deriveStatus(clampedScore),
                summary.toString(),
                strengths.stream().limit(3).toList(),
                actionSteps.stream().limit(3).toList(),
                goalTip,
                currency,
                true,
                SOURCE_FALLBACK
        );
    }

    private AiAdviceResponse buildOnboardingResponse(String currency) {
        return new AiAdviceResponse(
                0,
                "Getting Started",
                "You have not saved any budget plans or savings goals yet. Add your first monthly budget and a savings target so FinanceWise AI can deliver a personalized financial health audit.",
                List.of("Great first step exploring FinanceWise AI to improve your financial habits."),
                List.of(
                        "Create your first monthly budget plan in the Budget Planner to establish your savings rate.",
                        "Set one concrete savings goal (such as an emergency fund) in the Savings Planner.",
                        "Return here and run a fresh audit to get tailored recommendations in " + currency + "."
                ),
                "Start small: a starter emergency fund covering 1 month of core expenses creates immediate momentum.",
                currency,
                false,
                SOURCE_GUIDE
        );
    }

    private String buildGroundedChatPrompt(String userMessage, List<Document> guidelines) {
        if (guidelines == null || guidelines.isEmpty()) {
            return userMessage;
        }
        StringBuilder sb = new StringBuilder();
        appendGuidelinesBlock(sb, guidelines);
        sb.append("\nUser question: ").append(userMessage);
        return sb.toString();
    }

    private void appendGuidelinesBlock(StringBuilder sb, List<Document> guidelines) {
        sb.append("Reference Finance Guidelines:\n");
        sb.append("---\n");
        for (Document doc : guidelines) {
            String section = String.valueOf(doc.getMetadata().getOrDefault("section", "Guideline"));
            sb.append("[Section: ").append(section).append("]\n");
            sb.append(doc.getText()).append("\n\n");
        }
        sb.append("---\n");
    }

    private String buildAuditPrompt(String currency, List<BudgetPlan> plans, List<SavingsGoal> goals, List<Document> guidelines) {
        StringBuilder sb = new StringBuilder();
        sb.append("Perform a personalized personal finance audit using ONLY the user data and reference guidelines below.\n");
        sb.append("Preferred display currency: ").append(currency).append("\n");
        sb.append("Scoring guide: 0-39 = Needs Attention, 40-64 = Fair, 65-84 = Good, 85-100 = Strong.\n");
        sb.append("Provide: a concise 2-3 sentence summary, 1-3 specific strengths, exactly 3 concrete actionSteps, ");
        sb.append("and one goalTip referencing their savings goal(s) by name when available.\n");
        sb.append("Set hasSavedData to true, source to AI, and currency to ").append(currency).append(".\n\n");

        if (guidelines != null && !guidelines.isEmpty()) {
            appendGuidelinesBlock(sb, guidelines);
            sb.append('\n');
        }

        sb.append("SAVED BUDGET PLANS (showing most recent ")
                .append(Math.min(plans.size(), MAX_SNAPSHOT_ITEMS))
                .append(" of ").append(plans.size()).append("):\n");
        if (plans.isEmpty()) {
            sb.append("- None saved yet.\n");
        } else {
            plans.stream().limit(MAX_SNAPSHOT_ITEMS).forEach(plan -> sb.append(String.format(
                    "- %s (%s): income=%s, totalExpenses=%s [rent=%s, food=%s, transport=%s, entertainment=%s, other=%s], remainingSavings=%s, savingsPercent=%s%%, status=%s%n",
                    plan.getPlanName(),
                    plan.getCurrency(),
                    plan.getIncome(),
                    plan.getTotalExpenses(),
                    plan.getRent(),
                    plan.getFood(),
                    plan.getTransport(),
                    plan.getEntertainment(),
                    plan.getOther(),
                    plan.getRemainingSavings(),
                    plan.getSavingsPercent(),
                    plan.getStatus()
            )));
        }

        sb.append("\nSAVED SAVINGS GOALS (showing most recent ")
                .append(Math.min(goals.size(), MAX_SNAPSHOT_ITEMS))
                .append(" of ").append(goals.size()).append("):\n");
        if (goals.isEmpty()) {
            sb.append("- None saved yet.\n");
        } else {
            goals.stream().limit(MAX_SNAPSHOT_ITEMS).forEach(goal -> sb.append(String.format(
                    "- %s (%s): goalAmount=%s, savedAmount=%s, monthlySaving=%s, progressPercent=%s%%, monthsRemaining=%d, estimatedCompletion=%s%n",
                    goal.getGoalName(),
                    goal.getCurrency(),
                    goal.getGoalAmount(),
                    goal.getSavedAmount() == null ? "0.00" : goal.getSavedAmount(),
                    goal.getMonthlySaving(),
                    goal.getProgressPercent(),
                    goal.getMonthsRequired(),
                    goal.getEstimatedCompletionDate()
            )));
        }

        return sb.toString();
    }

    private int scoreFromSavingsRate(BigDecimal savingsPercent) {
        if (savingsPercent.compareTo(BigDecimal.valueOf(30)) >= 0) return 90;
        if (savingsPercent.compareTo(BigDecimal.valueOf(20)) >= 0) return 80;
        if (savingsPercent.compareTo(BigDecimal.valueOf(10)) >= 0) return 65;
        if (savingsPercent.compareTo(BigDecimal.ZERO) > 0) return 52;
        if (savingsPercent.compareTo(BigDecimal.ZERO) == 0) return 40;
        return 25;
    }

    private String summarizeDocument(String rawText, String section) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String text = rawText.trim();
        // Remove the repeated section heading on the first line so the fallback reads naturally.
        if (text.startsWith(section)) {
            text = text.substring(section.length()).trim();
        }
        text = text.replace("**", "").replaceAll("\\s+", " ").trim();
        if (text.length() <= FALLBACK_EXCERPT_LIMIT) {
            return text;
        }
        return text.substring(0, FALLBACK_EXCERPT_LIMIT).trim() + "...";
    }

    private String deriveStatus(int score) {
        if (score >= 85) return "Strong";
        if (score >= 65) return "Good";
        if (score >= 40) return "Fair";
        return "Needs Attention";
    }

    private String normalizeCurrency(String currency) {
        return (currency == null || currency.isBlank())
                ? "USD"
                : currency.trim().toUpperCase();
    }

    private BigDecimal safeMoney(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String formatMoney(BigDecimal value) {
        return safeMoney(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
