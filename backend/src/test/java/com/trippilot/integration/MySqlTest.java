package com.trippilot.integration;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.MySQLContainer;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.planning.plan.FakeTravel;
import com.trippilot.planning.plan.PlanAssembler;
import com.trippilot.travel.BookingGateway;
import com.trippilot.user.service.Consents;

/**
 * Runs the whole application against a real MySQL. One container is shared by all test classes.
 * To use a MySQL on this computer instead, create an empty database trippilot_test and set TEST_DB_PORT,
 * TEST_DB_USERNAME and TEST_DB_PASSWORD.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlTest.FixedClock.class)
public abstract class MySqlTest {

    protected static final String OPERATOR = "help@trippilot.example";
    protected static final String ADMIN = "admin@trippilot.example";
    protected static final String WEBHOOK_SECRET = "test-webhook-secret";

    /** Offers and trip dates stay valid however old these tests get. */
    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock testClock() {
            return FakeTravel.CLOCK;
        }
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    private JdbcClient events;

    @MockitoSpyBean
    protected PlanAssembler assembler;

    @MockitoBean
    protected BookingGateway providers;

    @BeforeEach
    void planWithFakeTravel() {
        PlanAssembler fake = new FakeTravel().assembler();
        doAnswer(call -> fake.assemble(call.getArgument(0), call.getArgument(1)))
                .when(assembler).assemble(any(), any());
        doAnswer(call -> fake.choose(call.getArgument(0), call.getArgument(1))).when(assembler).choose(any(), any());
        doAnswer(call -> fake.places(call.getArgument(0))).when(assembler).places(any());
        doAnswer(call -> fake.options(call.getArgument(0))).when(assembler).options(any());
        when(providers.book(any(), any())).thenAnswer(call -> "REF-" + call.getArgument(1));
    }

    private static final MySQLContainer<?> CONTAINER = startContainerIfNeeded();

    private static MySQLContainer<?> startContainerIfNeeded() {
        if (System.getenv("TEST_DB_PORT") != null) {
            return null;
        }
        // Testcontainers allows only 1 MB for a statement, which is too little for a ticket. MySQL itself allows 64 MB.
        MySQLContainer<?> container = new MySQLContainer<>("mysql:8.4").withCommand("--max-allowed-packet=64M");
        container.start();
        return container;
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        // Only the address changes, so that the tests use the connection settings of the real application.
        // All tests share one address and one frozen minute.
        registry.add("trippilot.rate-limits.auth", () -> 10_000);
        registry.add("trippilot.rate-limits.planning", () -> 10_000);
        registry.add("trippilot.rate-limits.guest-plans-per-hour", () -> 10_000);
        registry.add("trippilot.rate-limits.messages-per-hour", () -> 10_000);
        registry.add("trippilot.operator.name", () -> "Test Travels");
        registry.add("trippilot.operator.email", () -> OPERATOR);
        registry.add("trippilot.admin-emails", () -> "somebody@trippilot.example, " + ADMIN.toUpperCase());
        // The disk of whoever runs the tests is not our business.
        registry.add("trippilot.alarms.free-disk-mb", () -> 0);
        registry.add("DB_HOST", () -> CONTAINER == null ? "127.0.0.1" : CONTAINER.getHost());
        registry.add("DB_PORT", () -> CONTAINER == null ? System.getenv("TEST_DB_PORT")
                : CONTAINER.getMappedPort(MySQLContainer.MYSQL_PORT));
        registry.add("DB_NAME", () -> CONTAINER == null ? "trippilot_test" : CONTAINER.getDatabaseName());
        registry.add("DB_USERNAME", () -> CONTAINER == null ? System.getenv("TEST_DB_USERNAME")
                : CONTAINER.getUsername());
        registry.add("DB_PASSWORD", () -> CONTAINER == null ? System.getenv("TEST_DB_PASSWORD")
                : CONTAINER.getPassword());
        registry.add("jwt.secret", () -> "test-secret-key-for-trip-pilot-integration-tests-123456");
        registry.add("geoapify.api.key", () -> "");
        registry.add("trippilot.open-maps.enabled", () -> "false");
        registry.add("trippilot.photos.enabled", () -> "false");
        registry.add("spring.ai.openai.api-key", () -> "not-configured");
        registry.add("trippilot.demo-booking", () -> true);
        registry.add("razorpay.key-id", () -> "");
        registry.add("razorpay.webhook-secret", () -> WEBHOOK_SECRET);
        // Tests run the background jobs themselves, at a known moment.
        registry.add("trippilot.jobs.enabled", () -> false);
    }

    protected static final String PLAN = """
            {"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10",
             "endDate":"2027-02-15","travelers":2,"transport":"FLIGHT"}""";

    protected String register() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        register(email, "TestPassword123!");
        return email;
    }

    protected void register(String email, String password) throws Exception {
        mvc.perform(json(post("/api/v1/auth/register/{id}/confirm", askForAccount(email, password)),
                "{\"code\":\"%s\"}".formatted(emailed(email, "code")))).andExpect(status().isCreated());
    }

    /** Fills in the form for a new account, and returns the id to confirm. */
    protected String askForAccount(String email, String password) throws Exception {
        return JsonPath.read(body(mvc.perform(json(post("/api/v1/auth/register"), """
                {"email":"%s","password":"%s","firstName":"Test","lastName":"User","policiesVersion":"%s"}"""
                .formatted(email, password, Consents.VERSION))).andExpect(status().isAccepted())), "$.registrationId");
    }

    /** What the newest account email to this person contains: its "code" or "link", or "" when it has none. */
    protected String emailed(String email, String what) {
        return events.sql("""
                SELECT COALESCE(payload ->> '$.data.%s', '') FROM outbox_events
                WHERE topic = 'account.events' AND payload ->> '$.recipients[0].email' = ? ORDER BY id DESC LIMIT 1"""
                .formatted(what)).param(email).query(String.class).optional().orElse("");
    }

    protected int createPlan(String email, String plan) throws Exception {
        return JsonPath.read(body(mvc.perform(json(post("/api/v1/planning/plans"), plan).with(user(email)))
                .andExpect(status().isCreated())), "$.id");
    }

    protected int createPlan(String email) throws Exception {
        return createPlan(email, PLAN);
    }

    protected int approveTrip(String email) throws Exception {
        return approveTrip(email, PLAN);
    }

    protected int approveTrip(String email, String plan) throws Exception {
        return JsonPath.read(body(mvc.perform(
                post("/api/v1/planning/sessions/{id}/approve", createPlan(email, plan)).with(user(email)))
                .andExpect(status().isCreated())), "$.tripId");
    }

    protected static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    /** All tests share this account, because the address is a setting. */
    protected void registerAdmin() throws Exception {
        if (events.sql("SELECT COUNT(*) FROM users WHERE email = ?").param(ADMIN).query(Integer.class).single() == 0) {
            register(ADMIN, "TestPassword123!");
        }
    }

    protected static RequestPostProcessor admin() {
        return jwt().jwt(token -> token.subject(ADMIN)).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    protected static RequestPostProcessor user(String email) {
        return jwt().jwt(token -> token.subject(email));
    }
}
