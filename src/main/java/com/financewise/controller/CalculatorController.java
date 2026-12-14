package com.financewise.controller;

import com.financewise.dto.BudgetSplitRequest;
import com.financewise.dto.BudgetSplitResponse;
import com.financewise.dto.CompoundInterestRequest;
import com.financewise.dto.EmiRequest;
import com.financewise.dto.EmiResponse;
import com.financewise.dto.InterestRequest;
import com.financewise.dto.InterestResponse;
import com.financewise.service.CalculatorService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/calculators")
public class CalculatorController {

    private final CalculatorService calculatorService;

    public CalculatorController(CalculatorService calculatorService) {
        this.calculatorService = calculatorService;
    }

    @PostMapping("/emi")
    public ResponseEntity<EmiResponse> calculateEmi(@Valid @RequestBody EmiRequest request) {
        return ResponseEntity.ok(calculatorService.calculateEmi(request));
    }

    @PostMapping("/simple-interest")
    public ResponseEntity<InterestResponse> calculateSimpleInterest(@Valid @RequestBody InterestRequest request) {
        return ResponseEntity.ok(calculatorService.calculateSimpleInterest(request));
    }

    @PostMapping("/compound-interest")
    public ResponseEntity<InterestResponse> calculateCompoundInterest(
            @Valid @RequestBody CompoundInterestRequest request
    ) {
        return ResponseEntity.ok(calculatorService.calculateCompoundInterest(request));
    }

    @PostMapping("/budget-split")
    public ResponseEntity<BudgetSplitResponse> calculateBudgetSplit(@Valid @RequestBody BudgetSplitRequest request) {
        return ResponseEntity.ok(calculatorService.calculateBudgetSplit(request));
    }
}
