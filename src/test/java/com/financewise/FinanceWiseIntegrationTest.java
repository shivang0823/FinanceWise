package com.financewise;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.financewise.entity.User;
import com.financewise.security.GitHubEmailClient;
import com.financewise.service.AuthService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FinanceWiseIntegrationTest.TestAiConfig.class)
class FinanceWiseIntegrationTest {

    @TestConfiguration
    static class TestAiConfig {
        @Bean
        @Primary
        ChatModel stubChatModel() {
            return new ChatModel() {
                @Override
                public ChatResponse call(Prompt prompt) {
                    return new ChatResponse(List.of(
                            new Generation(new AssistantMessage("Try the 50-30-20 budgeting rule."))
                    ));
                }
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuthService authService;

    @Autowired
    private GitHubEmailClient gitHubEmailClient;

    @Autowired
    private RateLimiterRegistry rateLimiterRegistry;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Test
    void calculatorEndpointsComputeExpectedValuesAndValidateInputs() throws Exception {
        mockMvc.perform(post("/api/calculators/emi")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"principal": 100000, "annualRate": 8.5, "years": 5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyEmi", is(2051.65)))
                .andExpect(jsonPath("$.totalPayment", is(123099.19)))
                .andExpect(jsonPath("$.totalInterest", is(23099.19)));

        mockMvc.perform(post("/api/calculators/simple-interest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"principal": 5000, "annualRate": 6, "years": 3}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interestEarned", is(900.00)))
                .andExpect(jsonPath("$.totalAmount", is(5900.00)));

        mockMvc.perform(post("/api/calculators/compound-interest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"principal": 10000, "annualRate": 7, "years": 5, "frequency": 4}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.interestEarned", is(4147.78)))
                .andExpect(jsonPath("$.totalAmount", is(14147.78)));

        mockMvc.perform(post("/api/calculators/budget-split")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"income": 4000}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.needs", is(2000.00)))
                .andExpect(jsonPath("$.wants", is(1200.00)))
                .andExpect(jsonPath("$.savings", is(800.00)));

        // Invalid input returns 400 with fieldErrors
        mockMvc.perform(post("/api/calculators/emi")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"principal": -100, "annualRate": 8.5, "years": 5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.principal").exists());
    }

    @Test
    void budgetAndSavingsStatelessCalculationWorkForGuests() throws Exception {
        mockMvc.perform(post("/api/budget/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"income": 3000, "rent": 800, "food": 300, "transport": 150, "entertainment": 100, "other": 200}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalExpenses", is(1550.00)))
                .andExpect(jsonPath("$.remainingSavings", is(1450.00)))
                .andExpect(jsonPath("$.status", is("SURPLUS")));

        mockMvc.perform(post("/api/savings/calculate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalName": "New Laptop", "goalAmount": 2000, "monthlySaving": 250}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthsRequired", is(8)))
                .andExpect(jsonPath("$.progressPercent", is(12.5)));
    }

    @Test
    void savedPlansRequireAuthenticationAndIsolateUsers() throws Exception {
        // Anonymous access to saved plans is rejected with 401 JSON
        mockMvc.perform(get("/api/budget/plans"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        // Register user A
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Alice Test", "email": "alice@example.com", "password": "secret123", "preferredCurrency": "INR"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authenticated", is(true)))
                .andExpect(jsonPath("$.preferredCurrency", is("INR")))
                .andReturn();

        MockHttpSession aliceSession = (MockHttpSession) regResult.getRequest().getSession(false);

        // Duplicate email rejected
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Alice Duplicate", "email": "alice@example.com", "password": "secret123"}
                                """))
                .andExpect(status().isConflict());

        // Save a budget plan as Alice
        mockMvc.perform(post("/api/budget/plans")
                        .session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "April Plan", "currency": "INR", "income": 50000, "rent": 15000, "food": 8000, "transport": 3000, "entertainment": 2000, "other": 2000}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planName", is("April Plan")))
                .andExpect(jsonPath("$.remainingSavings", is(20000.00)));

        mockMvc.perform(get("/api/budget/plans").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].planName", is("April Plan")));

        // Save a savings goal as Alice
        mockMvc.perform(post("/api/savings/goals")
                        .session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalName": "Emergency Fund", "currency": "INR", "goalAmount": 120000, "monthlySaving": 10000}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.monthsRequired", is(12)));

        mockMvc.perform(get("/api/savings/goals").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Update preferred currency
        mockMvc.perform(patch("/api/auth/currency")
                        .session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currency": "USD"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredCurrency", is("USD")));

        // Logout invalidates session, then login works again
        mockMvc.perform(post("/api/auth/logout").session(aliceSession))
                .andExpect(status().isOk());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "alice@example.com", "password": "secret123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", is("alice@example.com")))
                .andReturn();

        MockHttpSession loggedInSession = (MockHttpSession) loginResult.getRequest().getSession(false);

        // Register user B and verify B cannot delete Alice's plan id 1
        MvcResult bobReg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Bob Test", "email": "bob@example.com", "password": "secret123"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        MockHttpSession bobSession = (MockHttpSession) bobReg.getRequest().getSession(false);

        mockMvc.perform(delete("/api/budget/plans/1").session(bobSession))
                .andExpect(status().isNotFound());

        // Alice can delete her own plan
        mockMvc.perform(delete("/api/budget/plans/1").session(loggedInSession))
                .andExpect(status().isOk());
    }

    @Test
    void contactEndpointValidatesAndPersists() throws Exception {
        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "John Smith", "email": "john@example.com", "phone": "+1 555-123-4567", "subject": "EMI Question", "message": "I would like more details about how EMI is computed."}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists());

        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Jo", "email": "bad-email", "subject": "Hi", "message": "Too short"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.message").exists());
    }

    @Test
    void updateBudgetPlanRecalculatesAndEnforcesUserIsolation() throws Exception {
        MockHttpSession ownerSession = registerUserAndGetSession("Update Owner", "update-owner@example.com");
        MockHttpSession otherSession = registerUserAndGetSession("Other User", "update-other@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/budget/plans")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "May Budget", "currency": "USD", "income": 4000, "rent": 1200, "food": 500, "transport": 200, "entertainment": 100, "other": 0}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("SURPLUS")))
                .andReturn();

        long planId = readId(createResult);

        // Another user cannot update owner's plan
        mockMvc.perform(put("/api/budget/plans/" + planId)
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "Hijacked", "currency": "USD", "income": 5000, "rent": 1000, "food": 0, "transport": 0, "entertainment": 0, "other": 0}
                                """))
                .andExpect(status().isNotFound());

        // Owner updates plan into a DEFICIT
        mockMvc.perform(put("/api/budget/plans/" + planId)
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "May Budget Revised", "currency": "EUR", "income": 3000, "rent": 1800, "food": 800, "transport": 300, "entertainment": 400, "other": 300}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) planId)))
                .andExpect(jsonPath("$.planName", is("May Budget Revised")))
                .andExpect(jsonPath("$.currency", is("EUR")))
                .andExpect(jsonPath("$.totalExpenses", is(3600.00)))
                .andExpect(jsonPath("$.remainingSavings", is(-600.00)))
                .andExpect(jsonPath("$.savingsPercent", is(-20.0)))
                .andExpect(jsonPath("$.status", is("DEFICIT")));
    }

    @Test
    void savingsGoalContributeRecalculatesSavedAmountProgressAndMonths() throws Exception {
        MockHttpSession ownerSession = registerUserAndGetSession("Saver One", "saver1@example.com");
        MockHttpSession otherSession = registerUserAndGetSession("Saver Two", "saver2@example.com");

        MvcResult createResult = mockMvc.perform(post("/api/savings/goals")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalName": "Vacation Fund", "currency": "USD", "goalAmount": 2000, "monthlySaving": 250}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.savedAmount", is(0.00)))
                .andExpect(jsonPath("$.monthsRequired", is(8)))
                .andReturn();

        long goalId = readId(createResult);

        // First contribution: $500 -> remaining $1500 -> ceil(1500/250) = 6 months, 25.0%
        mockMvc.perform(patch("/api/savings/goals/" + goalId + "/contribute")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountAdded": 500}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.savedAmount", is(500.00)))
                .andExpect(jsonPath("$.progressPercent", is(25.0)))
                .andExpect(jsonPath("$.monthsRequired", is(6)));

        // Invalid contribution rejected with 400
        mockMvc.perform(patch("/api/savings/goals/" + goalId + "/contribute")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountAdded": 0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amountAdded").exists());

        // Cross-user isolation returns 404
        mockMvc.perform(patch("/api/savings/goals/" + goalId + "/contribute")
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountAdded": 100}
                                """))
                .andExpect(status().isNotFound());

        // Completing goal caps progress at 100.0% and sets monthsRequired = 0
        mockMvc.perform(patch("/api/savings/goals/" + goalId + "/contribute")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountAdded": 1600}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.savedAmount", is(2100.00)))
                .andExpect(jsonPath("$.progressPercent", is(100.0)))
                .andExpect(jsonPath("$.monthsRequired", is(0)));
    }

    @Test
    void dashboardSummaryAggregatesUserDataAndRequiresAuth() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isUnauthorized());

        MockHttpSession session = registerUserAndGetSession("Dash User", "dash@example.com");

        // Empty state
        mockMvc.perform(get("/api/dashboard/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBudgetPlans", is(0)))
                .andExpect(jsonPath("$.totalSavingsGoals", is(0)))
                .andExpect(jsonPath("$.totalTargetSavings", is(0.00)))
                .andExpect(jsonPath("$.totalSavedSoFar", is(0.00)))
                .andExpect(jsonPath("$.averageSavingsRate", is(0.00)))
                .andExpect(jsonPath("$.latestBudgetStatus", is("NONE")));

        // Create 2 budget plans: savingsPercent 50.0 (SURPLUS) and 0.0 (BALANCED) -> avg 25.00, latest BALANCED
        mockMvc.perform(post("/api/budget/plans")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "Plan 1", "currency": "USD", "income": 2000, "rent": 1000, "food": 0, "transport": 0, "entertainment": 0, "other": 0}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/budget/plans")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "Plan 2", "currency": "USD", "income": 2000, "rent": 2000, "food": 0, "transport": 0, "entertainment": 0, "other": 0}
                                """))
                .andExpect(status().isCreated());

        // Create 2 savings goals and contribute to one
        MvcResult goal1 = mockMvc.perform(post("/api/savings/goals")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalName": "Laptop", "currency": "USD", "goalAmount": 1500, "monthlySaving": 300}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        mockMvc.perform(post("/api/savings/goals")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalName": "Bike", "currency": "USD", "goalAmount": 500, "monthlySaving": 100}
                                """))
                .andExpect(status().isCreated());

        long goal1Id = readId(goal1);
        mockMvc.perform(patch("/api/savings/goals/" + goal1Id + "/contribute")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountAdded": 450}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/summary").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBudgetPlans", is(2)))
                .andExpect(jsonPath("$.totalSavingsGoals", is(2)))
                .andExpect(jsonPath("$.totalTargetSavings", is(2000.00)))
                .andExpect(jsonPath("$.totalSavedSoFar", is(450.00)))
                .andExpect(jsonPath("$.averageSavingsRate", is(25.00)))
                .andExpect(jsonPath("$.latestBudgetStatus", is("BALANCED")));
    }

    @Test
    void corsAndOpenApiDocsAreEnabled() throws Exception {
        mockMvc.perform(options("/api/dashboard/summary")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/dashboard/summary']").exists())
                .andExpect(jsonPath("$.paths['/api/budget/plans/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/savings/goals/{id}/contribute'].patch").exists());
    }

    @Test
    void githubOAuth2AuthorizationEndpointRedirectsToGitHub() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/github"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", startsWith("https://github.com/login/oauth/authorize")));
    }

    @Test
    void oauth2UserProvisioningAndAuthenticatedApiAccessWork() throws Exception {
        User provisioned = authService.findOrCreateOAuthUser(
                "GITHUB",
                "gh-999001",
                "github-tester@example.com",
                "GitHub Tester"
        );
        assertEquals("GITHUB", provisioned.getAuthProvider());
        assertNotNull(provisioned.getPasswordHash());

        // Repeat OAuth login reuses existing account without duplicating
        User relinked = authService.findOrCreateOAuthUser(
                "GITHUB",
                "gh-999001",
                "github-tester@example.com",
                "GitHub Tester"
        );
        assertEquals(provisioned.getId(), relinked.getId());

        // Local password login for OAuth-only user returns 401 (never 500)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "github-tester@example.com", "password": "anypassword"}
                                """))
                .andExpect(status().isUnauthorized());

        OAuth2User oauth2User = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                Map.of("email", "github-tester@example.com", "name", "GitHub Tester"),
                "email"
        );

        mockMvc.perform(get("/api/auth/me").with(oauth2Login().oauth2User(oauth2User)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated", is(true)))
                .andExpect(jsonPath("$.email", is("github-tester@example.com")))
                .andExpect(jsonPath("$.authProvider", is("GITHUB")));

        mockMvc.perform(post("/api/budget/plans")
                        .with(oauth2Login().oauth2User(oauth2User))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "GitHub Plan", "currency": "USD", "income": 5000, "rent": 1500, "food": 500, "transport": 0, "entertainment": 0, "other": 0}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planName", is("GitHub Plan")));

        mockMvc.perform(get("/api/dashboard/summary").with(oauth2Login().oauth2User(oauth2User)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBudgetPlans", is(1)));
    }

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void rateLimitersEnforce429TooManyRequestsOnContactAndLogin() throws Exception {
        int remainingContact = rateLimiterRegistry.rateLimiter("contactLimiter")
                .getMetrics()
                .getAvailablePermissions();

        for (int i = 0; i < remainingContact; i++) {
            mockMvc.perform(post("/api/contact")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name": "Rate Tester", "email": "rate@example.com", "subject": "Rate Limit Check", "message": "Testing contact endpoint rate limiter capacity."}
                                    """))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Rate Tester", "email": "rate@example.com", "subject": "Rate Limit Check", "message": "This request should be rejected with 429 Too Many Requests."}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.status", is(429)))
                .andExpect(jsonPath("$.error", is("Too Many Requests")));

        int remainingLogin = rateLimiterRegistry.rateLimiter("loginLimiter")
                .getMetrics()
                .getAvailablePermissions();

        for (int i = 0; i < remainingLogin; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email": "nonexistent@example.com", "password": "wrongpassword"}
                                    """))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "nonexistent@example.com", "password": "wrongpassword"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.status", is(429)))
                .andExpect(jsonPath("$.error", is("Too Many Requests")));
    }

    @Test
    void githubEmailCircuitBreakerOpensOnFailuresAndFallsBackGracefully() {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("githubEmailBreaker");
        breaker.reset();
        assertEquals(CircuitBreaker.State.CLOSED, breaker.getState());

        // minimum-number-of-calls=3 with 100% failure rate (>50% threshold) trips breaker to OPEN
        for (int i = 0; i < 3; i++) {
            String fallbackResult = gitHubEmailClient.fetchPrimaryEmail("dummy-token");
            assertNull(fallbackResult);
        }

        assertEquals(CircuitBreaker.State.OPEN, breaker.getState());
        // Subsequent call in OPEN state still invokes graceful fallback without throwing
        assertNull(gitHubEmailClient.fetchPrimaryEmail("dummy-token"));
        breaker.reset();
    }

    @Test
    void aiAskEndpointRequiresAuthValidatesInputAndReturnsAnswer() throws Exception {
        // Anonymous requests are rejected with 401 JSON
        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "How should I start budgeting?"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        MockHttpSession session = registerUserAndGetSession("AI User", "ai-user@example.com");

        // Blank question returns 400 with fieldErrors
        mockMvc.perform(post("/api/ai/ask")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.question").exists());

        mockMvc.perform(post("/api/ai/ask")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "How should I start budgeting?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer", is("Try the 50-30-20 budgeting rule.")));
    }

    private MockHttpSession registerUserAndGetSession(String fullName, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "%s", "email": "%s", "password": "secret123", "preferredCurrency": "USD"}
                                """.formatted(fullName, email)))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private long readId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
