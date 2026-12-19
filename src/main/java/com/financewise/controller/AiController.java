package com.financewise.controller;

import com.financewise.dto.AiAdviceResponse;
import com.financewise.dto.AiAskRequest;
import com.financewise.dto.AiAskResponse;
import com.financewise.dto.AiChatRequest;
import com.financewise.dto.AiChatResponse;
import com.financewise.entity.User;
import com.financewise.service.AiCoachService;
import com.financewise.service.AuthService;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated AI Financial Coach endpoints protected by Resilience4j rate limiting.
 *
 * <p>Placing {@code @RateLimiter(name = "aiCoachLimiter")} at the controller boundary ensures
 * excessive requests fail fast with HTTP 429 before touching the database, RAG vector store,
 * or the service-layer {@code aiServiceBreaker} circuit breaker.
 */
@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiCoachService aiCoachService;
    private final AuthService authService;

    public AiController(AiCoachService aiCoachService, AuthService authService) {
        this.aiCoachService = aiCoachService;
        this.authService = authService;
    }

    @PostMapping("/ask")
    @RateLimiter(name = "aiCoachLimiter")
    public ResponseEntity<AiAskResponse> ask(
            @Valid @RequestBody AiAskRequest request,
            Authentication authentication
    ) {
        authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(aiCoachService.ask(request.question()));
    }

    @PostMapping("/analyze")
    @RateLimiter(name = "aiCoachLimiter")
    public ResponseEntity<AiAdviceResponse> analyze(Authentication authentication) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(aiCoachService.analyzeFinances(user));
    }

    @PostMapping("/chat")
    @RateLimiter(name = "aiCoachLimiter")
    public ResponseEntity<AiChatResponse> chat(
            @Valid @RequestBody AiChatRequest request,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(aiCoachService.chat(user, request.message()));
    }
}
