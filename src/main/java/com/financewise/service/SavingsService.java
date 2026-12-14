package com.financewise.service;

import com.financewise.dto.SavingsCalculateRequest;
import com.financewise.dto.SavingsContributeRequest;
import com.financewise.dto.SavingsGoalResponse;
import com.financewise.entity.SavingsGoal;
import com.financewise.entity.User;
import com.financewise.exception.ApiException;
import com.financewise.repository.SavingsGoalRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Computes savings goal timelines and manages saved goals for authenticated users.
 */
@Service
public class SavingsService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final SavingsGoalRepository savingsGoalRepository;

    public SavingsService(SavingsGoalRepository savingsGoalRepository) {
        this.savingsGoalRepository = savingsGoalRepository;
    }

    public SavingsGoalResponse calculate(SavingsCalculateRequest request) {
        SavingsGoal computed = computeGoal(request);
        return toResponse(computed);
    }

    @Transactional
    public SavingsGoalResponse saveGoal(User user, SavingsCalculateRequest request) {
        SavingsGoal goal = computeGoal(request);
        goal.setUser(user);
        SavingsGoal saved = savingsGoalRepository.save(goal);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SavingsGoalResponse> listGoals(Long userId) {
        return savingsGoalRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SavingsGoalResponse contribute(Long userId, Long goalId, SavingsContributeRequest request) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Savings goal not found."));

        BigDecimal currentSaved = goal.getSavedAmount() == null ? BigDecimal.ZERO : goal.getSavedAmount();
        BigDecimal added = request.amountAdded().setScale(2, RoundingMode.HALF_UP);
        BigDecimal updatedSaved = currentSaved.add(added).setScale(2, RoundingMode.HALF_UP);

        BigDecimal remainingAmount = goal.getGoalAmount().subtract(updatedSaved).max(BigDecimal.ZERO);
        int monthsRequired = remainingAmount.compareTo(BigDecimal.ZERO) == 0
                ? 0
                : remainingAmount.divide(goal.getMonthlySaving(), 0, RoundingMode.CEILING).intValue();
        LocalDate estimatedCompletionDate = LocalDate.now().plusMonths(monthsRequired);

        BigDecimal rawPercent = updatedSaved
                .multiply(HUNDRED)
                .divide(goal.getGoalAmount(), 1, RoundingMode.HALF_UP);
        BigDecimal progressPercent = rawPercent.min(HUNDRED).setScale(1, RoundingMode.HALF_UP);

        goal.setSavedAmount(updatedSaved);
        goal.setMonthsRequired(monthsRequired);
        goal.setEstimatedCompletionDate(estimatedCompletionDate);
        goal.setProgressPercent(progressPercent);

        SavingsGoal saved = savingsGoalRepository.save(goal);
        return toResponse(saved);
    }

    @Transactional
    public void deleteGoal(Long userId, Long goalId) {
        SavingsGoal goal = savingsGoalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Savings goal not found."));
        savingsGoalRepository.delete(goal);
    }

    private SavingsGoal computeGoal(SavingsCalculateRequest request) {
        BigDecimal goalAmount = request.goalAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal monthlySaving = request.monthlySaving().setScale(2, RoundingMode.HALF_UP);

        // Ceiling division to determine full months needed to reach the goal
        int monthsRequired = goalAmount.divide(monthlySaving, 0, RoundingMode.CEILING).intValue();
        LocalDate estimatedCompletionDate = LocalDate.now().plusMonths(monthsRequired);

        BigDecimal rawPercent = monthlySaving
                .multiply(HUNDRED)
                .divide(goalAmount, 1, RoundingMode.HALF_UP);
        BigDecimal progressPercent = rawPercent.min(HUNDRED).setScale(1, RoundingMode.HALF_UP);

        String currency = (request.currency() == null || request.currency().isBlank())
                ? "USD"
                : request.currency().trim().toUpperCase();

        SavingsGoal goal = new SavingsGoal();
        goal.setGoalName(request.goalName().trim());
        goal.setCurrency(currency);
        goal.setGoalAmount(goalAmount);
        goal.setMonthlySaving(monthlySaving);
        goal.setSavedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        goal.setMonthsRequired(monthsRequired);
        goal.setEstimatedCompletionDate(estimatedCompletionDate);
        goal.setProgressPercent(progressPercent);
        return goal;
    }

    private SavingsGoalResponse toResponse(SavingsGoal goal) {
        BigDecimal savedAmount = goal.getSavedAmount() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : goal.getSavedAmount().setScale(2, RoundingMode.HALF_UP);
        return new SavingsGoalResponse(
                goal.getId(),
                goal.getGoalName(),
                goal.getCurrency(),
                goal.getGoalAmount(),
                goal.getMonthlySaving(),
                savedAmount,
                goal.getMonthsRequired(),
                goal.getEstimatedCompletionDate(),
                goal.getProgressPercent(),
                goal.getCreatedAt()
        );
    }
}
