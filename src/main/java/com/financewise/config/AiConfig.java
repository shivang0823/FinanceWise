package com.financewise.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures the Spring AI ChatClient backed by the OpenAI-compatible Google AI Studio endpoint.
 */
@Configuration
public class AiConfig {

    private static final String DEFAULT_SYSTEM_PROMPT = """
            You are FinanceWise AI, a helpful personal finance assistant.
            Provide clear, concise, practical guidance on budgeting, saving, debt repayment,
            and financial planning. Keep answers easy to understand and avoid giving
            licensed legal, tax, or regulated investment advice.
            """;

    @Bean
    public ChatClient chatClient(ChatClient.Builder chatClientBuilder) {
        return chatClientBuilder
                .defaultSystem(DEFAULT_SYSTEM_PROMPT)
                .build();
    }
}
