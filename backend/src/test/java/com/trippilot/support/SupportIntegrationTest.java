package com.trippilot.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.integration.MySqlTest;
import com.trippilot.user.service.Consents;

class SupportIntegrationTest extends MySqlTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private SupportService support;

    // ---------------- Consent ----------------

    @Test
    void anAccountNeedsConsentToTheTermsOnTheScreen() throws Exception {
        String form = """
                {"email":"%s@example.com","password":"TestPassword123!","firstName":"Test"%s}""";
        mvc.perform(json(post("/api/v1/auth/register"), form.formatted(UUID.randomUUID(), "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Please agree to the terms")));
        mvc.perform(json(post("/api/v1/auth/register"),
                form.formatted(UUID.randomUUID(), ",\"policiesVersion\":\"2020-01-01\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Our terms have changed")));

        String email = register();
        assertThat(jdbc.sql("""
                SELECT c.version FROM consents c JOIN users u ON u.id = c.user_id
                WHERE u.email = ? AND c.agreed_at = '2027-01-01 04:00:00'""").param(email).query(String.class).single())
                .isEqualTo(Consents.VERSION);
    }

    @Test
    void peopleWhoJoinedEarlierAgreeToTheNewTerms() throws Exception {
        String email = register();
        jdbc.sql("UPDATE consents SET version = 'older' WHERE user_id = (SELECT id FROM users WHERE email = ?)")
                .param(email).update();
        mvc.perform(get("/api/v1/users/me").with(user(email))).andExpect(jsonPath("$.agreedToPolicies").value(false));

        String agree = "{\"version\":\"%s\"}";
        mvc.perform(json(post("/api/v1/users/me/agreements"), agree.formatted("older")).with(user(email)))
                .andExpect(status().isBadRequest());
        for (int i = 0; i < 2; i++) {
            mvc.perform(json(post("/api/v1/users/me/agreements"), agree.formatted(Consents.VERSION)).with(user(email)))
                    .andExpect(status().isNoContent());
        }
        mvc.perform(get("/api/v1/users/me").with(user(email))).andExpect(jsonPath("$.agreedToPolicies").value(true));
        mvc.perform(get("/api/v1/users/me/data").with(user(email)))
                .andExpect(jsonPath("$.agreements.length()").value(2));
    }

    // ---------------- Writing to us ----------------

    @Test
    void everybodySeesWhoRunsTheWebsite() throws Exception {
        mvc.perform(get("/api/v1/support")).andExpect(jsonPath("$.name").value("Test Travels"))
                .andExpect(jsonPath("$.email").value(OPERATOR));
    }

    @Test
    void aVisitorGetsANumberAndTheOperatorGetsTheMessage() throws Exception {
        String visitor = UUID.randomUUID() + "@example.com";
        String reference = reference(write(visitor, "The map stays empty").andExpect(status().isCreated()));

        assertThat(reference).matches("TP-[A-Z2-9]{7}");
        assertThat(emailed(OPERATOR, "message")).isEqualTo("The map stays empty");
        assertThat(emailed(OPERATOR, "replyTo")).isEqualTo(visitor);
        assertThat(emailed(visitor, "reference")).isEqualTo(reference);
        assertThat(emailed(visitor, "message")).as("nobody can send text to strangers").isEmpty();
    }

    @Test
    void aStrangersMailboxDoesNotFillUp() throws Exception {
        String visitor = UUID.randomUUID() + "@example.com";
        for (int i = 0; i < 7; i++) {
            write(visitor, "Again").andExpect(status().isCreated());
        }
        assertThat(jdbc.sql("SELECT COUNT(*) FROM outbox_events WHERE payload ->> '$.recipients[0].email' = ?")
                .param(visitor).query(Integer.class).single()).isEqualTo(5);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM contact_messages WHERE email = ?").param(visitor)
                .query(Integer.class).single()).as("but no message is lost").isEqualTo(7);
    }

    @Test
    void theAnswerGoesToTheAccountOfWhoeverIsSignedIn() throws Exception {
        String email = register();
        String reference = reference(mvc.perform(json(post("/api/v1/support/messages"),
                message("somebody-else@example.com", "Hello")).with(user(email))).andExpect(status().isCreated()));
        assertThat(emailed(email, "reference")).isEqualTo(reference);
        mvc.perform(get("/api/v1/users/me/data").with(user(email)))
                .andExpect(jsonPath("$.messagesToUs[0].reference").value(reference));
    }

    @Test
    void incompleteMessagesAreRefused() throws Exception {
        write("not an address", "Hello").andExpect(status().isBadRequest());
        write("a@example.com", " ").andExpect(status().isBadRequest());
        write("a@example.com", "x".repeat(2001)).andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/v1/support/messages"),
                message("a@example.com", "Hello").replace("Asha", "Asha\\r\\nBcc: everybody@example.com")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void messagesAreKeptForAYear() throws Exception {
        String recent = reference(write("a@example.com", "Recent"));
        String old = reference(write("a@example.com", "Old"));
        jdbc.sql("UPDATE contact_messages SET created_at = '2025-12-31' WHERE reference = ?").param(old).update();
        support.deleteOld();
        assertThat(jdbc.sql("SELECT reference FROM contact_messages WHERE reference IN (?, ?)").params(recent, old)
                .query(String.class).list()).containsExactly(recent);
    }

    private ResultActions write(String email, String text) throws Exception {
        return mvc.perform(json(post("/api/v1/support/messages"), message(email, text)));
    }

    private static String message(String email, String text) {
        return """
                {"topic":"PROBLEM","name":"Asha","email":"%s","message":"%s"}""".formatted(email, text);
    }

    private static String reference(ResultActions result) throws Exception {
        return JsonPath.read(body(result), "$.reference");
    }
}
