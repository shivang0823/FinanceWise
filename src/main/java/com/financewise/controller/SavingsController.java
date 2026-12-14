package com.financewise.controller;

import com.financewise.dto.SavingsCalculateRequest;
import com.financewise.dto.SavingsContributeRequest;
import com.financewise.dto.SavingsGoalResponse;
import com.financewise.entity.User;
import com.financewise.service.AuthService;
import com.financewise.service.SavingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/savings")
public class SavingsController {

    private final SavingsService savingsService;
    private final AuthService authService;

    public SavingsController(SavingsService savingsService, AuthService authService) {
        this.savingsService = savingsService;
        this.authService = authService;
    }

    @PostMapping("/calculate")
    public ResponseEntity<SavingsGoalResponse> calculate(@Valid @RequestBody SavingsCalculateRequest request) {
        return ResponseEntity.ok(savingsService.calculate(request));
    }

    @PostMapping("/goals")
    public ResponseEntity<SavingsGoalResponse> saveGoal(
            @Valid @RequestBody SavingsCalculateRequest request,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsService.saveGoal(user, request));
    }

    @GetMapping("/goals")
    public ResponseEntity<List<SavingsGoalResponse>> listGoals(Authentication authentication) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(savingsService.listGoals(user.getId()));
    }

    @PatchMapping("/goals/{id}/contribute")
    public ResponseEntity<SavingsGoalResponse> contribute(
            @PathVariable Long id,
            @Valid @RequestBody SavingsContributeRequest request,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(savingsService.contribute(user.getId(), id, request));
    }

    @DeleteMapping("/goals/{id}")
    public ResponseEntity<Map<String, String>> deleteGoal(
            @PathVariable Long id,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        savingsService.deleteGoal(user.getId(), id);
        return ResponseEntity.ok(Map.of("message", "Savings goal deleted."));
    }
}
