package com.financewise.service;

import com.financewise.dto.BudgetSplitRequest;
import com.financewise.dto.BudgetSplitResponse;
import com.financewise.dto.CompoundInterestRequest;
import com.financewise.dto.EmiRequest;
import com.financewise.dto.EmiResponse;
import com.financewise.dto.InterestRequest;
import com.financewise.dto.InterestResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Stateless financial calculation service for EMI, Simple/Compound Interest, and 50-30-20 split.
 */
@Service
public class CalculatorService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public EmiResponse calculateEmi(EmiRequest request) {
        double p = request.principal().doubleValue();
        double monthlyRate = (request.annualRate().doubleValue() / 12.0) / 100.0;
        double months = request.years().doubleValue() * 12.0;

        double growthFactor = Math.pow(1.0 + monthlyRate, months);
        double emiValue = (p * monthlyRate * growthFactor) / (growthFactor - 1.0);
        double totalPaymentValue = emiValue * months;
        double totalInterestValue = totalPaymentValue - p;

        return new EmiResponse(
                roundMoney(emiValue),
                roundMoney(totalPaymentValue),
                roundMoney(totalInterestValue)
        );
    }

    public InterestResponse calculateSimpleInterest(InterestRequest request) {
        BigDecimal interest = request.principal()
                .multiply(request.annualRate())
                .multiply(request.years())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal total = request.principal()
                .setScale(2, RoundingMode.HALF_UP)
                .add(interest);

        return new InterestResponse(interest, total);
    }

    public InterestResponse calculateCompoundInterest(CompoundInterestRequest request) {
        double p = request.principal().doubleValue();
        double r = request.annualRate().doubleValue() / 100.0;
        double t = request.years().doubleValue();
        int n = request.frequency();

        double totalAmount = p * Math.pow(1.0 + (r / n), n * t);
        double interest = totalAmount - p;

        return new InterestResponse(roundMoney(interest), roundMoney(totalAmount));
    }

    public BudgetSplitResponse calculateBudgetSplit(BudgetSplitRequest request) {
        BigDecimal income = request.income();
        BigDecimal needs = income.multiply(BigDecimal.valueOf(0.50)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal wants = income.multiply(BigDecimal.valueOf(0.30)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal savings = income.multiply(BigDecimal.valueOf(0.20)).setScale(2, RoundingMode.HALF_UP);

        return new BudgetSplitResponse(needs, wants, savings);
    }

    private BigDecimal roundMoney(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
