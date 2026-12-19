package com.financewise.controller;

import com.financewise.dto.AiAdviceResponse;
import com.financewise.dto.AiAskRequest;
import com.financewise.dto.AiAskResponse;
import com.financewise.dto.AiChatRequest;
import com.financewise.dto.AiChatResponse;
import com.financewise.entity.User;
import com.financewise.service.AiCoachService;
import com.financewise.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
    public ResponseEntity<AiAskResponse> ask(
            @Valid @RequestBody AiAskRequest request,
            Authentication authentication
    ) {
        authService.requireCurrentUser(authentication);
        String answer = aiCoachService.ask(request.question());
        return ResponseEntity.ok(new AiAskResponse(answer));
    }

    @PostMapping("/analyze")
    public ResponseEntity<AiAdviceResponse> analyze(Authentication authentication) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(aiCoachService.analyzeFinances(user));
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(
            @Valid @RequestBody AiChatRequest request,
            Authentication authentication
    ) {
        User user = authService.requireCurrentUser(authentication);
        return ResponseEntity.ok(aiCoachService.chat(user, request.message()));
    }
}
