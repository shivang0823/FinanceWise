package com.financewise.controller;

import com.financewise.dto.BudgetCalculateRequest;
import com.financewise.dto.BudgetPlanResponse;
import com.financewise.entity.User;
import com.financewise.service.AuthService;
import com.financewise.service.BudgetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/budget")
public class BudgetController {

    private final BudgetService budgetService;
    private final AuthService authService;

    public BudgetController(BudgetService budgetService, AuthService authService) {
        this.budgetService = budgetService;
        this.authService = authService;
    }

    @PostMapping("/calculate")
    public ResponseEntity<BudgetPlanResponse> calculate(@Valid @RequestBody BudgetCalculateRequest request) {
        return ResponseEntity.ok(budgetService.calculate(request));
    }

    @PostMapping("/plans")
    public ResponseEntity<BudgetPlanResponse> savePlan(
            @Valid @RequestBody BudgetCalculateRequest request,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(budgetService.savePlan(user, request));
    }

    @GetMapping("/plans")
    public ResponseEntity<List<BudgetPlanResponse>> listPlans(Authentication authentication) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(budgetService.listPlans(user.getId()));
    }

    @PutMapping("/plans/{id}")
    public ResponseEntity<BudgetPlanResponse> updatePlan(
            @PathVariable Long id,
            @Valid @RequestBody BudgetCalculateRequest request,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(budgetService.updatePlan(user.getId(), id, request));
    }

    @DeleteMapping("/plans/{id}")
    public ResponseEntity<Map<String, String>> deletePlan(
            @PathVariable Long id,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        budgetService.deletePlan(user.getId(), id);
        return ResponseEntity.ok(Map.of("message", "Budget plan deleted."));
    }
}
