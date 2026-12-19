package com.financewise.ai;

import com.financewise.dto.BudgetSplitRequest;
import com.financewise.dto.BudgetSplitResponse;
import com.financewise.entity.BudgetPlan;
import com.financewise.entity.SavingsGoal;
import com.financewise.entity.User;
import com.financewise.repository.BudgetPlanRepository;
import com.financewise.repository.SavingsGoalRepository;
import com.financewise.service.CalculatorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Per-request, user-scoped tool container passed to Spring AI's ChatClient.tools(...).
 *
 * <p>How Spring AI invokes these tools:
 * Spring AI scans every method annotated with {@link Tool}, generates a JSON schema from
 * its description and {@link ToolParam} parameters, and sends that schema to Gemini.
 * When Gemini decides it needs real user data or exact math, it returns a tool-call
 * instruction; Spring AI executes the matching Java method here, feeds the returned
 * string back to Gemini, and lets Gemini write the final answer.
 *
 * <p>Security design:
 * The authenticated {@link User} is bound in the constructor for this single request.
 * Neither {@code userId} nor {@code email} is exposed as a {@link ToolParam}, so a
 * prompt-injection attempt cannot ask the AI to read another user's records.
 */
public class UserFinanceTools {

    private static final Logger log = LoggerFactory.getLogger(UserFinanceTools.class);
    private static final int MAX_ITEMS = 5;
    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);

    private final User user;
    private final String preferredCurrency;
    private final BudgetPlanRepository budgetPlanRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final CalculatorService calculatorService;
    private final List<String> toolsUsed;

    public UserFinanceTools(
            User user,
            BudgetPlanRepository budgetPlanRepository,
            SavingsGoalRepository savingsGoalRepository,
            CalculatorService calculatorService,
            List<String> toolsUsed
    ) {
        this.user = user;
        this.preferredCurrency = normalizeCurrency(user.getPreferredCurrency());
        this.budgetPlanRepository = budgetPlanRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.calculatorService = calculatorService;
        this.toolsUsed = toolsUsed;
    }

    @Tool(description = "Fetch the logged-in user's most recent saved budget plans including monthly income, total expenses, savings surplus, and currency.")
    public String getMyBudgetSummary() {
        toolsUsed.add("getMyBudgetSummary");
        log.info("[AI TOOL] getMyBudgetSummary invoked for userId={}", user.getId());

        List<BudgetPlan> plans = budgetPlanRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        if (plans.isEmpty()) {
            return "No saved budget plans found.";
        }

        StringBuilder sb = new StringBuilder();
        int shown = Math.min(plans.size(), MAX_ITEMS);
        sb.append("Saved budget plans (showing latest ").append(shown)
                .append(" of ").append(plans.size()).append("):\n");

        plans.stream().limit(MAX_ITEMS).forEach(plan -> sb.append(String.format(
                "- %s (%s): income=%s, totalExpenses=%s, remainingSavings=%s, savingsPercent=%s%%, status=%s%n",
                plan.getPlanName(),
                normalizeCurrency(plan.getCurrency()),
                formatMoney(plan.getIncome()),
                formatMoney(plan.getTotalExpenses()),
                formatMoney(plan.getRemainingSavings()),
                plan.getSavingsPercent(),
                plan.getStatus()
        )));

        return sb.toString().trim();
    }

    @Tool(description = "Fetch the logged-in user's saved savings goals including target amount, current saved amount, remaining amount, monthly contribution, and progress percentage.")
    public String getMySavingsGoals() {
        toolsUsed.add("getMySavingsGoals");
        log.info("[AI TOOL] getMySavingsGoals invoked for userId={}", user.getId());

        List<SavingsGoal> goals = savingsGoalRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        if (goals.isEmpty()) {
            return "No saved savings goals found.";
        }

        StringBuilder sb = new StringBuilder();
        int shown = Math.min(goals.size(), MAX_ITEMS);
        sb.append("Saved savings goals (showing latest ").append(shown)
                .append(" of ").append(goals.size()).append("):\n");

        goals.stream().limit(MAX_ITEMS).forEach(goal -> {
            BigDecimal target = goal.getGoalAmount() == null ? BigDecimal.ZERO : goal.getGoalAmount();
            BigDecimal saved = goal.getSavedAmount() == null ? BigDecimal.ZERO : goal.getSavedAmount();
            BigDecimal remaining = target.subtract(saved).max(BigDecimal.ZERO);

            sb.append(String.format(
                    "- %s (%s): target=%s, saved=%s, remaining=%s, monthlyContribution=%s, progress=%s%%, monthsRemaining=%d%n",
                    goal.getGoalName(),
                    normalizeCurrency(goal.getCurrency()),
                    formatMoney(target),
                    formatMoney(saved),
                    formatMoney(remaining),
                    formatMoney(goal.getMonthlySaving()),
                    goal.getProgressPercent(),
                    goal.getMonthsRequired()
            ));
        });

        return sb.toString().trim();
    }

    @Tool(description = "Calculate exact months and years needed to reach a savings target given the current saved amount and monthly contribution using exact BigDecimal math.")
    public String calculateSavingsTimeline(
            @ToolParam(description = "Total savings target amount (must be 0 or greater).") BigDecimal targetAmount,
            @ToolParam(description = "Amount already saved so far (must be 0 or greater; defaults to 0 if omitted).") BigDecimal currentSaved,
            @ToolParam(description = "Planned monthly savings contribution (must be greater than 0).") BigDecimal monthlyContribution
    ) {
        toolsUsed.add("calculateSavingsTimeline");
        log.info("[AI TOOL] calculateSavingsTimeline invoked with targetAmount={}, currentSaved={}, monthlyContribution={}",
                targetAmount, currentSaved, monthlyContribution);

        if (targetAmount == null || targetAmount.compareTo(BigDecimal.ZERO) < 0) {
            return "Invalid input: targetAmount must be 0 or greater.";
        }
        if (monthlyContribution == null || monthlyContribution.compareTo(BigDecimal.ZERO) <= 0) {
            return "Invalid input: monthlyContribution must be greater than 0.";
        }

        BigDecimal safeSaved = (currentSaved == null || currentSaved.compareTo(BigDecimal.ZERO) < 0)
                ? BigDecimal.ZERO
                : currentSaved;
        BigDecimal remaining = targetAmount.subtract(safeSaved).max(BigDecimal.ZERO);

        if (remaining.compareTo(BigDecimal.ZERO) == 0) {
            return String.format(
                    "Target already reached! target=%s %s, currentSaved=%s %s, remaining=0.00 %s, monthsRequired=0 (0.0 years).",
                    formatMoney(targetAmount), preferredCurrency,
                    formatMoney(safeSaved), preferredCurrency,
                    preferredCurrency
            );
        }

        BigDecimal months = remaining.divide(monthlyContribution, 0, RoundingMode.CEILING);
        BigDecimal years = months.divide(TWELVE, 1, RoundingMode.HALF_UP);

        return String.format(
                "Savings timeline (%s): target=%s, currentSaved=%s, remaining=%s, monthlyContribution=%s, monthsRequired=%s (approx %s years).",
                preferredCurrency,
                formatMoney(targetAmount),
                formatMoney(safeSaved),
                formatMoney(remaining),
                formatMoney(monthlyContribution),
                months.toPlainString(),
                years.toPlainString()
        );
    }

    @Tool(description = "Calculate exact 50/30/20 monthly budget allocation (Needs 50%, Wants 30%, Savings 20%) for a given monthly income using exact BigDecimal math.")
    public String calculateBudgetSplit(
            @ToolParam(description = "Monthly net income amount (must be greater than 0).") BigDecimal monthlyIncome
    ) {
        toolsUsed.add("calculateBudgetSplit");
        log.info("[AI TOOL] calculateBudgetSplit invoked with monthlyIncome={}", monthlyIncome);

        if (monthlyIncome == null || monthlyIncome.compareTo(BigDecimal.ZERO) <= 0) {
            return "Invalid input: monthlyIncome must be greater than 0.";
        }

        BudgetSplitResponse split = calculatorService.calculateBudgetSplit(new BudgetSplitRequest(monthlyIncome));

        return String.format(
                "50/30/20 budget split (%s) for monthly income %s: Needs (50%%)=%s, Wants (30%%)=%s, Savings (20%%)=%s.",
                preferredCurrency,
                formatMoney(monthlyIncome),
                formatMoney(split.needs()),
                formatMoney(split.wants()),
                formatMoney(split.savings())
        );
    }

    private String normalizeCurrency(String currency) {
        return (currency == null || currency.isBlank())
                ? "USD"
                : currency.trim().toUpperCase();
    }

    private String formatMoney(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value)
                .setScale(2, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
