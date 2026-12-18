package com.financewise.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * Handles AI financial guidance prompts via Spring AI ChatClient.
 */
@Service
public class AiCoachService {

    private final ChatClient chatClient;

    public AiCoachService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public String ask(String question) {
        return chatClient.prompt()
                .user(question.trim())
                .call()
                .content();
    }
}
