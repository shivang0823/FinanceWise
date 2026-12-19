package com.financewise.service;

import com.financewise.ai.KnowledgeBaseService;
import com.financewise.ai.UserFinanceTools;
import com.financewise.dto.AiAdviceResponse;
import com.financewise.dto.AiChatResponse;
import com.financewise.entity.BudgetPlan;
import com.financewise.entity.SavingsGoal;
import com.financewise.entity.User;
import com.financewise.exception.ApiException;
import com.financewise.repository.BudgetPlanRepository;
import com.financewise.repository.SavingsGoalRepository;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Handles AI financial guidance prompts and structured personalized audits via Spring AI ChatClient.
 */
@Service
public class AiCoachService {

    private static final int MAX_SNAPSHOT_ITEMS = 5;
    private static final int RAG_TOP_K = 2;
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

    public String ask(String question) {
        return chatClient.prompt()
                .user(question.trim())
                .call()
                .content();
    }

    /**
     * Interactive AI chat powered by RAG ({@code SimpleVectorStore}) and Spring AI @Tool calling.
     * Retrieves the top 2 relevant finance guideline sections to ground the prompt and creates a
     * fresh per-request UserFinanceTools instance bound to the authenticated user.
     */
    @Transactional(readOnly = true)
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
                guidelinesUsed
        );
    }

    @Transactional(readOnly = true)
    public AiAdviceResponse analyzeFinances(User user) {
        String currency = (user.getPreferredCurrency() == null || user.getPreferredCurrency().isBlank())
                ? "USD"
                : user.getPreferredCurrency().trim().toUpperCase();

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
                true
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
                false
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
        sb.append("Set hasSavedData to true and currency to ").append(currency).append(".\n\n");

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

    private String deriveStatus(int score) {
        if (score >= 85) return "Strong";
        if (score >= 65) return "Good";
        if (score >= 40) return "Fair";
        return "Needs Attention";
    }
}
