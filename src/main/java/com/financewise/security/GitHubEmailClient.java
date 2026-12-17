package com.financewise.security;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Fetches private verified emails from GitHub's /user/emails API
 * protected by a Resilience4j Circuit Breaker with graceful fallback.
 */
@Component
public class GitHubEmailClient {

    private final RestClient restClient;
    private final String githubEmailsUrl;

    @Autowired
    public GitHubEmailClient(
            @Value("${app.github.emails-url:https://api.github.com/user/emails}") String githubEmailsUrl
    ) {
        this(RestClient.create(), githubEmailsUrl);
    }

    GitHubEmailClient(RestClient restClient, String githubEmailsUrl) {
        this.restClient = restClient;
        this.githubEmailsUrl = githubEmailsUrl;
    }

    @CircuitBreaker(name = "githubEmailBreaker", fallbackMethod = "fallbackEmail")
    public String fetchPrimaryEmail(String accessToken) {
        List<Map<String, Object>> emails = restClient.get()
                .uri(githubEmailsUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (emails == null || emails.isEmpty()) {
            return null;
        }

        return emails.stream()
                .filter(e -> Boolean.TRUE.equals(e.get("primary")) && Boolean.TRUE.equals(e.get("verified")))
                .map(e -> (String) e.get("email"))
                .findFirst()
                .or(() -> emails.stream()
                        .filter(e -> Boolean.TRUE.equals(e.get("verified")))
                        .map(e -> (String) e.get("email"))
                        .findFirst())
                .or(() -> emails.stream()
                        .map(e -> (String) e.get("email"))
                        .findFirst())
                .orElse(null);
    }

    @SuppressWarnings("unused")
    private String fallbackEmail(String accessToken, Throwable throwable) {
        return null;
    }
}
