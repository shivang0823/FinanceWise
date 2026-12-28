package com.financewise;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.financewise.ai.UserFinanceTools;
import com.financewise.entity.User;
import com.financewise.repository.BudgetPlanRepository;
import com.financewise.repository.SavingsGoalRepository;
import com.financewise.repository.UserRepository;
import com.financewise.security.GitHubEmailClient;
import com.financewise.service.AuthService;
import com.financewise.service.CalculatorService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
        AtomicReference<String> lastAiPrompt() {
            return new AtomicReference<>("");
        }

        @Bean
        AtomicReference<RuntimeException> simulatedAiFailure() {
            return new AtomicReference<>(null);
        }

        @Bean
        @Primary
        ChatModel stubChatModel(
                AtomicReference<String> lastAiPrompt,
                AtomicReference<RuntimeException> simulatedAiFailure
        ) {
            ToolCallingManager toolCallingManager = ToolCallingManager.builder().build();
            return new ChatModel() {
                @Override
                public ChatResponse call(Prompt prompt) {
                    RuntimeException failure = simulatedAiFailure.get();
                    if (failure != null) {
                        throw failure;
                    }
                    String content = prompt.getContents();
                    lastAiPrompt.set(content == null ? "" : content);

                    if (content != null && content.contains("SAVED BUDGET PLANS")) {
                        String json = """
                                {
                                  "healthScore": 78,
                                  "healthStatus": "Good",
                                  "summary": "You maintain a healthy monthly surplus and are actively funding your Emergency Fund.",
                                  "strengths": ["Consistent monthly surplus", "Active emergency fund contributions"],
                                  "actionSteps": [
                                    "Automate a monthly transfer to your Emergency Fund.",
                                    "Cap entertainment spending at 10% of net income.",
                                    "Review your savings rate quarterly."
                                  ],
                                  "goalTip": "Increase your Emergency Fund contribution by 2000 INR/month to finish sooner.",
                                  "currency": "INR",
                                  "hasSavedData": true
                                }
                                """;
                        return new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
                    }
                    if (content != null && content.contains("FinanceWise AI Financial Coach")) {
                        // Exercise Spring AI's real ToolCallingManager so UserFinanceTools @Tool execution is verified offline.
                        if (prompt.getOptions() instanceof ToolCallingChatOptions toolOptions
                                && !toolOptions.getToolCallbacks().isEmpty()) {
                            AssistantMessage.ToolCall toolCall = new AssistantMessage.ToolCall(
                                    "call-test-1",
                                    "function",
                                    "getMySavingsGoals",
                                    "{}"
                            );
                            AssistantMessage toolRequest = new AssistantMessage(
                                    "",
                                    Map.of(),
                                    List.of(toolCall)
                            );
                            ChatResponse toolCallResponse = new ChatResponse(List.of(new Generation(toolRequest)));
                            ToolExecutionResult executionResult = toolCallingManager.executeToolCalls(prompt, toolCallResponse);
                            assertNotNull(executionResult);
                        }
                        return new ChatResponse(List.of(
                                new Generation(new AssistantMessage("Based on your FinanceWise tools and guidelines, aim for 3 to 6 months of essential expenses."))
                        ));
                    }
                    return new ChatResponse(List.of(
                            new Generation(new AssistantMessage("Try the 50-30-20 budgeting rule."))
                    ));
                }

                @Override
                public ChatOptions getDefaultOptions() {
                    return ToolCallingChatOptions.builder().build();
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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BudgetPlanRepository budgetPlanRepository;

    @Autowired
    private SavingsGoalRepository savingsGoalRepository;

    @Autowired
    private CalculatorService calculatorService;

    @Autowired
    private AtomicReference<String> lastAiPrompt;

    @Autowired
    private AtomicReference<RuntimeException> simulatedAiFailure;

    @BeforeEach
    void resetAiResilienceState() {
        simulatedAiFailure.set(null);
        circuitBreakerRegistry.circuitBreaker("aiServiceBreaker").reset();
    }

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

        // Only /actuator/health is permitted publicly (other actuator endpoints stay blocked)
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));

        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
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
                .andExpect(jsonPath("$.answer", is("Try the 50-30-20 budgeting rule.")))
                .andExpect(jsonPath("$.source", is("AI")));
    }

    @Test
    void aiAnalyzeEndpointRequiresAuthHandlesEmptyDataAndReturnsStructuredAdvice() throws Exception {
        // Anonymous requests are rejected with 401 JSON
        mockMvc.perform(post("/api/ai/analyze"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        // Register user with INR preference and zero saved plans/goals
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Audit User", "email": "audit-user@example.com", "password": "secret123", "preferredCurrency": "INR"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        MockHttpSession session = (MockHttpSession) regResult.getRequest().getSession(false);

        // No saved data -> onboarding response without calling LLM
        mockMvc.perform(post("/api/ai/analyze").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasSavedData", is(false)))
                .andExpect(jsonPath("$.healthScore", is(0)))
                .andExpect(jsonPath("$.healthStatus", is("Getting Started")))
                .andExpect(jsonPath("$.currency", is("INR")))
                .andExpect(jsonPath("$.strengths", hasSize(1)))
                .andExpect(jsonPath("$.actionSteps", hasSize(3)));

        // Save a budget plan and savings goal for this user
        mockMvc.perform(post("/api/budget/plans")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "Monthly INR Budget", "currency": "INR", "income": 80000, "rent": 20000, "food": 12000, "transport": 5000, "entertainment": 6000, "other": 7000}
                                """))
                .andExpect(status().isCreated());

        MvcResult goalRes = mockMvc.perform(post("/api/savings/goals")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalName": "Emergency Fund", "currency": "INR", "goalAmount": 120000, "monthlySaving": 15000}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long goalId = readId(goalRes);

        mockMvc.perform(patch("/api/savings/goals/" + goalId + "/contribute")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountAdded": 30000}
                                """))
                .andExpect(status().isOk());

        // With saved data -> structured AiAdviceResponse parsed via BeanOutputConverter
        mockMvc.perform(post("/api/ai/analyze").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasSavedData", is(true)))
                .andExpect(jsonPath("$.healthScore", is(78)))
                .andExpect(jsonPath("$.healthStatus", is("Good")))
                .andExpect(jsonPath("$.currency", is("INR")))
                .andExpect(jsonPath("$.strengths", hasSize(2)))
                .andExpect(jsonPath("$.actionSteps", hasSize(3)))
                .andExpect(jsonPath("$.goalTip").isNotEmpty())
                .andExpect(jsonPath("$.source", is("AI")));
    }

    @Test
    void aiChatEndpointRequiresAuthValidatesInputAndReturnsReply() throws Exception {
        // Anonymous requests are rejected with 401 JSON
        mockMvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "How long will my emergency fund take?"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)));

        MockHttpSession session = registerUserAndGetSession("Chat User", "chat-user@example.com");

        // Blank message returns 400 with fieldErrors
        mockMvc.perform(post("/api/ai/chat")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.message").exists());

        // Valid authenticated chat request injects RAG guidelines, invokes @Tool, and returns AiChatResponse
        mockMvc.perform(post("/api/ai/chat")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"message": "How many months of emergency fund do I need?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("How many months of emergency fund do I need?")))
                .andExpect(jsonPath("$.reply", is("Based on your FinanceWise tools and guidelines, aim for 3 to 6 months of essential expenses.")))
                .andExpect(jsonPath("$.model").isNotEmpty())
                .andExpect(jsonPath("$.toolsUsed", hasSize(1)))
                .andExpect(jsonPath("$.toolsUsed[0]", is("getMySavingsGoals")))
                .andExpect(jsonPath("$.guidelinesUsed", hasSize(2)))
                .andExpect(jsonPath("$.guidelinesUsed[0]", is("Emergency Fund Sizing")))
                .andExpect(jsonPath("$.source", is("AI")));

        String capturedPrompt = lastAiPrompt.get();
        assertTrue(capturedPrompt.contains("Reference Finance Guidelines:"));
        assertTrue(capturedPrompt.contains("Emergency Fund Sizing"));
    }

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void aiCircuitBreakerFallsBackGracefullyAndRateLimiterReturns429() throws Exception {
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Resilience AI User", "email": "resilience-ai@example.com", "password": "secret123", "preferredCurrency": "INR"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        MockHttpSession session = (MockHttpSession) regResult.getRequest().getSession(false);

        mockMvc.perform(post("/api/budget/plans")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "Fallback Budget", "currency": "INR", "income": 60000, "rent": 18000, "food": 10000, "transport": 4000, "entertainment": 4000, "other": 4000}
                                """))
                .andExpect(status().isCreated());

        // Simulate upstream Gemini failure to verify @CircuitBreaker fallback methods
        simulatedAiFailure.set(new RuntimeException("Simulated Gemini outage"));
        try {
            mockMvc.perform(post("/api/ai/analyze").session(session))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.source", is("FALLBACK")))
                    .andExpect(jsonPath("$.hasSavedData", is(true)))
                    .andExpect(jsonPath("$.currency", is("INR")))
                    .andExpect(jsonPath("$.healthScore", org.hamcrest.Matchers.allOf(
                            org.hamcrest.Matchers.greaterThanOrEqualTo(0),
                            org.hamcrest.Matchers.lessThanOrEqualTo(100)
                    )))
                    .andExpect(jsonPath("$.actionSteps", hasSize(3)));

            mockMvc.perform(post("/api/ai/chat")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"message": "How many months of emergency fund do I need?"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.source", is("FALLBACK")))
                    .andExpect(jsonPath("$.model", is("rule-based-fallback")))
                    .andExpect(jsonPath("$.toolsUsed", hasSize(0)))
                    .andExpect(jsonPath("$.guidelinesUsed", hasSize(2)))
                    .andExpect(jsonPath("$.guidelinesUsed[0]", is("Emergency Fund Sizing")));

            mockMvc.perform(post("/api/ai/ask")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"question": "What is the 50/30/20 rule?"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.source", is("FALLBACK")))
                    .andExpect(jsonPath("$.model", is("rule-based-fallback")));
        } finally {
            simulatedAiFailure.set(null);
            circuitBreakerRegistry.circuitBreaker("aiServiceBreaker").reset();
        }

        // Exceed aiCoachLimiter on POST /api/ai/ask and verify 429 never counts as breaker failure
        CircuitBreaker aiBreaker = circuitBreakerRegistry.circuitBreaker("aiServiceBreaker");
        assertEquals(0, aiBreaker.getMetrics().getNumberOfFailedCalls());

        int remaining = rateLimiterRegistry.rateLimiter("aiCoachLimiter")
                .getMetrics()
                .getAvailablePermissions();

        for (int i = 0; i < remaining; i++) {
            mockMvc.perform(post("/api/ai/ask")
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"question": "Quick budgeting tip?"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.source", is("AI")));
        }

        mockMvc.perform(post("/api/ai/ask")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question": "One request too many?"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"))
                .andExpect(jsonPath("$.status", is(429)))
                .andExpect(jsonPath("$.error", is("Too Many Requests")))
                .andExpect(jsonPath("$.message", is("Too many requests. Please wait a minute and try again.")));

        assertEquals(0, aiBreaker.getMetrics().getNumberOfFailedCalls());
    }

    @Test
    void userFinanceToolsComputeExactMathTrackCallsAndIsolateUsers() throws Exception {
        MvcResult ownerReg = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Tool Owner", "email": "tool-owner@example.com", "password": "secret123", "preferredCurrency": "INR"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        MockHttpSession ownerSession = (MockHttpSession) ownerReg.getRequest().getSession(false);
        registerUserAndGetSession("Other Tool User", "tool-other@example.com");

        User owner = userRepository.findByEmailIgnoreCase("tool-owner@example.com").orElseThrow();
        User otherUser = userRepository.findByEmailIgnoreCase("tool-other@example.com").orElseThrow();

        // Save a budget plan and savings goal for owner only
        mockMvc.perform(post("/api/budget/plans")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"planName": "Tool Test Budget", "currency": "INR", "income": 80000, "rent": 20000, "food": 10000, "transport": 5000, "entertainment": 5000, "other": 0}
                                """))
                .andExpect(status().isCreated());

        MvcResult goalRes = mockMvc.perform(post("/api/savings/goals")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goalName": "Laptop Fund", "currency": "INR", "goalAmount": 100000, "monthlySaving": 10000}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long goalId = readId(goalRes);

        mockMvc.perform(patch("/api/savings/goals/" + goalId + "/contribute")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amountAdded": 25000}
                                """))
                .andExpect(status().isOk());

        List<String> ownerToolsUsed = new ArrayList<>();
        UserFinanceTools ownerTools = new UserFinanceTools(
                owner, budgetPlanRepository, savingsGoalRepository, calculatorService, ownerToolsUsed
        );

        String budgetSummary = ownerTools.getMyBudgetSummary();
        assertTrue(budgetSummary.contains("Tool Test Budget"));
        assertTrue(budgetSummary.contains("income=80000.00"));
        assertTrue(budgetSummary.contains("remainingSavings=40000.00"));

        String goalsSummary = ownerTools.getMySavingsGoals();
        assertTrue(goalsSummary.contains("Laptop Fund"));
        assertTrue(goalsSummary.contains("target=100000.00"));
        assertTrue(goalsSummary.contains("saved=25000.00"));
        assertTrue(goalsSummary.contains("remaining=75000.00"));

        String timeline = ownerTools.calculateSavingsTimeline(
                new BigDecimal("100000"),
                new BigDecimal("25000"),
                new BigDecimal("10000")
        );
        assertTrue(timeline.contains("remaining=75000.00"));
        assertTrue(timeline.contains("monthsRequired=8"));
        assertTrue(timeline.contains("INR"));

        String alreadyReached = ownerTools.calculateSavingsTimeline(
                new BigDecimal("50000"),
                new BigDecimal("55000"),
                new BigDecimal("5000")
        );
        assertTrue(alreadyReached.contains("Target already reached!"));
        assertTrue(alreadyReached.contains("monthsRequired=0"));

        String invalidTimeline = ownerTools.calculateSavingsTimeline(
                new BigDecimal("50000"),
                BigDecimal.ZERO,
                BigDecimal.ZERO
        );
        assertTrue(invalidTimeline.contains("Invalid input"));

        String split = ownerTools.calculateBudgetSplit(new BigDecimal("80000"));
        assertTrue(split.contains("Needs (50%)=40000.00"));
        assertTrue(split.contains("Wants (30%)=24000.00"));
        assertTrue(split.contains("Savings (20%)=16000.00"));
        assertTrue(split.contains("INR"));

        String invalidSplit = ownerTools.calculateBudgetSplit(BigDecimal.ZERO);
        assertTrue(invalidSplit.contains("Invalid input"));

        assertEquals(List.of(
                "getMyBudgetSummary",
                "getMySavingsGoals",
                "calculateSavingsTimeline",
                "calculateSavingsTimeline",
                "calculateSavingsTimeline",
                "calculateBudgetSplit",
                "calculateBudgetSplit"
        ), ownerToolsUsed);

        // Ensure another user's tool holder cannot see owner's records
        List<String> otherToolsUsed = new ArrayList<>();
        UserFinanceTools otherTools = new UserFinanceTools(
                otherUser, budgetPlanRepository, savingsGoalRepository, calculatorService, otherToolsUsed
        );
        assertEquals("No saved budget plans found.", otherTools.getMyBudgetSummary());
        assertEquals("No saved savings goals found.", otherTools.getMySavingsGoals());
        assertEquals(List.of("getMyBudgetSummary", "getMySavingsGoals"), otherToolsUsed);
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
