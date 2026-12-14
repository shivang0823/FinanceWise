package com.financewise.service;

import com.financewise.dto.DashboardSummaryResponse;
import com.financewise.repository.BudgetPlanRepository;
import com.financewise.repository.SavingsGoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Aggregates user-scoped budget and savings goal metrics for the dashboard overview.
 */
@Service
public class DashboardService {

    private final BudgetPlanRepository budgetPlanRepository;
    private final SavingsGoalRepository savingsGoalRepository;

    public DashboardService(
            BudgetPlanRepository budgetPlanRepository,
            SavingsGoalRepository savingsGoalRepository
    ) {
        this.budgetPlanRepository = budgetPlanRepository;
        this.savingsGoalRepository = savingsGoalRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Long userId) {
        long totalBudgetPlans = budgetPlanRepository.countByUserId(userId);
        long totalSavingsGoals = savingsGoalRepository.countByUserId(userId);

        BigDecimal rawTarget = savingsGoalRepository.sumGoalAmountByUserId(userId);
        BigDecimal totalTargetSavings = (rawTarget == null ? BigDecimal.ZERO : rawTarget)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal rawSaved = savingsGoalRepository.sumSavedAmountByUserId(userId);
        BigDecimal totalSavedSoFar = (rawSaved == null ? BigDecimal.ZERO : rawSaved)
                .setScale(2, RoundingMode.HALF_UP);

        Double rawAverage = budgetPlanRepository.findAverageSavingsRateByUserId(userId);
        BigDecimal averageSavingsRate = rawAverage == null || totalBudgetPlans == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(rawAverage).setScale(2, RoundingMode.HALF_UP);

        String latestBudgetStatus = budgetPlanRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(userId)
                .map(plan -> plan.getStatus().name())
                .orElse("NONE");

        return new DashboardSummaryResponse(
                totalBudgetPlans,
                totalSavingsGoals,
                totalTargetSavings,
                totalSavedSoFar,
                averageSavingsRate,
                latestBudgetStatus
        );
    }
}
