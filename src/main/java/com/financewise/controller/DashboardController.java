package com.financewise.controller;

import com.financewise.dto.DashboardSummaryResponse;
import com.financewise.entity.User;
import com.financewise.service.AuthService;
import com.financewise.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final AuthService authService;

    public DashboardController(DashboardService dashboardService, AuthService authService) {
        this.dashboardService = dashboardService;
        this.authService = authService;
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummaryResponse> summary(Authentication authentication) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(dashboardService.getSummary(user.getId()));
    }
}
