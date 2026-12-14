package com.financewise.service;

import com.financewise.dto.BudgetCalculateRequest;
import com.financewise.dto.BudgetPlanResponse;
import com.financewise.entity.BudgetPlan;
import com.financewise.entity.BudgetStatus;
import com.financewise.entity.User;
import com.financewise.exception.ApiException;
import com.financewise.repository.BudgetPlanRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Computes monthly budget breakdowns and manages saved user budget plans.
 */
@Service
public class BudgetService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final BudgetPlanRepository budgetPlanRepository;

    public BudgetService(BudgetPlanRepository budgetPlanRepository) {
        this.budgetPlanRepository = budgetPlanRepository;
    }

    /**
     * Stateless calculation endpoint used by both guests and authenticated users.
     */
    public BudgetPlanResponse calculate(BudgetCalculateRequest request) {
        BudgetPlan computed = computePlan(request);
        return toResponse(computed);
    }

    /**
     * Calculates and persists a budget plan for the authenticated user.
     */
    @Transactional
    public BudgetPlanResponse savePlan(User user, BudgetCalculateRequest request) {
        BudgetPlan plan = computePlan(request);
        plan.setUser(user);
        BudgetPlan saved = budgetPlanRepository.save(plan);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<BudgetPlanResponse> listPlans(Long userId) {
        return budgetPlanRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public BudgetPlanResponse updatePlan(Long userId, Long planId, BudgetCalculateRequest request) {
        BudgetPlan plan = budgetPlanRepository.findByIdAndUserId(planId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Budget plan not found."));
        applyComputedFields(plan, request);
        BudgetPlan updated = budgetPlanRepository.save(plan);
        return toResponse(updated);
    }

    @Transactional
    public void deletePlan(Long userId, Long planId) {
        BudgetPlan plan = budgetPlanRepository.findByIdAndUserId(planId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Budget plan not found."));
        budgetPlanRepository.delete(plan);
    }

    private BudgetPlan computePlan(BudgetCalculateRequest request) {
        BudgetPlan plan = new BudgetPlan();
        applyComputedFields(plan, request);
        return plan;
    }

    private void applyComputedFields(BudgetPlan plan, BudgetCalculateRequest request) {
        BigDecimal income = scaleMoney(request.income());
        BigDecimal rent = nonNegativeOrZero(request.rent());
        BigDecimal food = nonNegativeOrZero(request.food());
        BigDecimal transport = nonNegativeOrZero(request.transport());
        BigDecimal entertainment = nonNegativeOrZero(request.entertainment());
        BigDecimal other = nonNegativeOrZero(request.other());

        BigDecimal totalExpenses = rent.add(food).add(transport).add(entertainment).add(other);
        BigDecimal remainingSavings = income.subtract(totalExpenses);

        BudgetStatus status;
        int cmp = remainingSavings.compareTo(BigDecimal.ZERO);
        if (cmp > 0) {
            status = BudgetStatus.SURPLUS;
        } else if (cmp == 0) {
            status = BudgetStatus.BALANCED;
        } else {
            status = BudgetStatus.DEFICIT;
        }

        // Percentage of income saved (or overspent when negative)
        BigDecimal savingsPercent = remainingSavings
                .multiply(HUNDRED)
                .divide(income, 1, RoundingMode.HALF_UP);

        String planName = (request.planName() == null || request.planName().isBlank())
                ? "Monthly Budget"
                : request.planName().trim();
        String currency = (request.currency() == null || request.currency().isBlank())
                ? "USD"
                : request.currency().trim().toUpperCase();

        plan.setPlanName(planName);
        plan.setCurrency(currency);
        plan.setIncome(income);
        plan.setRent(rent);
        plan.setFood(food);
        plan.setTransport(transport);
        plan.setEntertainment(entertainment);
        plan.setOther(other);
        plan.setTotalExpenses(totalExpenses);
        plan.setRemainingSavings(remainingSavings);
        plan.setSavingsPercent(savingsPercent);
        plan.setStatus(status);
    }

    private BigDecimal nonNegativeOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : scaleMoney(value);
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private BudgetPlanResponse toResponse(BudgetPlan plan) {
        return new BudgetPlanResponse(
                plan.getId(),
                plan.getPlanName(),
                plan.getCurrency(),
                plan.getIncome(),
                plan.getRent(),
                plan.getFood(),
                plan.getTransport(),
                plan.getEntertainment(),
                plan.getOther(),
                plan.getTotalExpenses(),
                plan.getRemainingSavings(),
                plan.getSavingsPercent(),
                plan.getStatus(),
                plan.getCreatedAt()
        );
    }
}
