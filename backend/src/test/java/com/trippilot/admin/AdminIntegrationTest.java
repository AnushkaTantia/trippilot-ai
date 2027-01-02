package com.trippilot.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.integration.MySqlTest;

class AdminIntegrationTest extends MySqlTest {

    private static final String PASSWORD = "TestPassword123!";

    @Autowired
    private JdbcClient jdbc;

    private String email;
    private Long id;

    @BeforeEach
    void somebodyNeedsHelp() throws Exception {
        registerAdmin();
        email = register();
        id = jdbc.sql("SELECT id FROM users WHERE email = ?").param(email).query(Long.class).single();
    }

    @Test
    void onlyAdminsGetIn() throws Exception {
        for (String path : List.of("/api/v1/admin/overview", "/api/v1/admin/people/" + id, "/api/v1/admin/messages",
                "/actuator/metrics")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization", login(email))).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization", login(ADMIN))).andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/users/me").with(user(email))).andExpect(jsonPath("$.admin").value(false));
        mvc.perform(get("/api/v1/users/me").with(user(ADMIN))).andExpect(jsonPath("$.admin").value(true));
    }

    @Test
    void theOverviewHasEveryHourOfTheLastDay() throws Exception {
        mvc.perform(get("/api/v1/admin/overview").with(admin())).andExpect(status().isOk())
                .andExpect(jsonPath("$.hours.length()").value(24))
                .andExpect(jsonPath("$.hours[23].startedAt").value("2027-01-01T04:00:00"))
                .andExpect(jsonPath("$.parts[0].state").value("OK"));
        mvc.perform(get("/api/v1/admin/problems").with(admin())).andExpect(status().isOk());
    }

    @Test
    void peopleAreFoundByAddressNameAndBookingNumber() throws Exception {
        int trip = approveTrip(email);
        jdbc.sql("""
                INSERT INTO own_bookings (trip_id, type, title, starts_at, reference, booked_by, created_at)
                VALUES (?, 'TRAIN', 'Train', '2027-02-10', ?, ?, '2027-01-01')""").params(trip, "PNR" + id, id).update();

        for (String words : List.of(email.toUpperCase(), " " + email.substring(0, 20), "PNR" + id)) {
            assertThat(JsonPath.<List<String>>read(body(search(words)), "$.people[*].email")).contains(email);
        }
        assertThat(JsonPath.<List<String>>read(body(search("%%%")), "$.people[*]")).as("a percent sign").isEmpty();
        search("ab").andExpect(status().isBadRequest());

        for (int i = 0; i < 2; i++) {
            mvc.perform(get("/api/v1/admin/people/{id}", id).with(admin()))
                    .andExpect(jsonPath("$.account.name").value("Test User"))
                    .andExpect(jsonPath("$.account.devices").value(1))
                    .andExpect(jsonPath("$.trips[0].ownBookings").value(1));
        }
        mvc.perform(get("/api/v1/users/me/data").with(user(email)))
                .andExpect(jsonPath("$.whatOurTeamDidWithYourAccount.length()").value(1))
                .andExpect(jsonPath("$.whatOurTeamDidWithYourAccount[0].action").value("LOOKED"));
        mvc.perform(get("/api/v1/admin/people/999999999").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void blockingEndsEveryLoginAndCanBeUndone() throws Exception {
        String token = login(email);
        step("people/" + id + "/block", "Sends spam", "wrong").andExpect(status().isBadRequest());
        step("people/" + id + "/block", " ", PASSWORD).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/users/me").header("Authorization", token)).andExpect(status().isOk());

        step("people/" + id + "/block", "Sends spam", PASSWORD).andExpect(status().isNoContent());
        assertThat(emailed(email, "reason")).isEqualTo("Sends spam");
        mvc.perform(get("/api/v1/users/me").header("Authorization", token)).andExpect(status().isUnauthorized());
        tryLogin(email, PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail", containsString("blocked")));
        tryLogin(email, "WrongPassword1!").andExpect(jsonPath("$.detail").value("Email or password is not right."));
        step("people/" + id + "/block", "Again", PASSWORD).andExpect(status().isConflict());

        step("people/" + id + "/unblock", "A mistake", PASSWORD).andExpect(status().isNoContent());
        tryLogin(email, PASSWORD).andExpect(status().isOk());
        mvc.perform(get("/api/v1/admin/people/{id}", id).with(admin()))
                .andExpect(jsonPath("$.history[1].action").value("BLOCKED"))
                .andExpect(jsonPath("$.history[1].admin").value(ADMIN))
                .andExpect(jsonPath("$.history[1].reason").value("Sends spam"));
    }

    @Test
    void adminsAreNotBlockedAndLostPhonesAreSignedOut() throws Exception {
        Long admin = jdbc.sql("SELECT id FROM users WHERE email = ?").param(ADMIN).query(Long.class).single();
        step("people/" + admin + "/block", "Oops", PASSWORD).andExpect(status().isConflict());

        String token = login(email);
        step("people/" + id + "/sign-out", "Lost the phone", PASSWORD).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/users/me").header("Authorization", token)).andExpect(status().isUnauthorized());
        tryLogin(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void paymentsCanBePaidBackWithAReason() throws Exception {
        int trip = approveTrip(email);
        int checkout = JsonPath.read(body(mvc.perform(post("/api/v1/trips/{id}/checkouts", trip)
                .header("Idempotency-Key", "k").with(user(email))).andExpect(status().isCreated())), "$.id");
        String payBack = "{\"amount\":%s,\"reason\":\"Sorry\",\"password\":\"" + PASSWORD + "\"}";
        String path = "/api/v1/admin/payments/" + checkout;
        mvc.perform(json(post(path + "/pay-back"), payBack.formatted("10")).with(admin()))
                .andExpect(status().isConflict());
        step("payments/" + checkout + "/cancel", "Sorry", PASSWORD).andExpect(status().isConflict());

        jdbc.sql("UPDATE checkouts SET status = 'CONFIRMED', payment_id = ? WHERE id = ?")
                .params("demo_pay_" + checkout, checkout).update();
        jdbc.sql("UPDATE bookings SET status = 'BOOKED' WHERE checkout_id = ?").param(checkout).update();
        mvc.perform(json(post(path + "/pay-back"), payBack.formatted("99999999")).with(admin()))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post(path + "/pay-back"), payBack.formatted("10")).with(user(email)))
                .andExpect(status().isForbidden());
        mvc.perform(json(post(path + "/pay-back"), payBack.formatted("10")).with(admin()))
                .andExpect(status().isNoContent());
        mvc.perform(get(path).with(admin())).andExpect(jsonPath("$.details.goodwill").value(10.0))
                .andExpect(jsonPath("$.canCancel").value(true))
                .andExpect(jsonPath("$.history[?(@.action == 'PAID_BACK')].amount").value(10.0));
        step("payments/" + checkout + "/cancel", "Sorry", PASSWORD).andExpect(status().isNoContent());
        mvc.perform(get(path).with(admin())).andExpect(jsonPath("$.payment.status").value("CANCELLING"));
        assertThat(JsonPath.<List<Integer>>read(body(search("demo_pay_" + checkout)), "$.payments[*].id"))
                .containsExactly(checkout);
    }

    @Test
    void aMessageGetsOneAnswer() throws Exception {
        String reference = JsonPath.read(body(mvc.perform(json(post("/api/v1/support/messages"), """
                {"topic":"COMPLAINT","name":"Asha","email":"x@example.com","message":"The price was wrong"}""")
                .with(user(email))).andExpect(status().isCreated())), "$.reference");
        assertThat(JsonPath.<List<Object>>read(body(mvc.perform(get("/api/v1/admin/messages").with(admin()))),
                "$[?(@.reference == '%s')].answerBy".formatted(reference))).containsExactly("2027-02-01T04:00:00");

        String path = "/api/v1/admin/messages/" + reference;
        mvc.perform(json(post(path + "/answer"), "{\"text\":\" \"}").with(admin())).andExpect(status().isBadRequest());
        mvc.perform(json(post(path + "/answer"), "{\"text\":\"We are sorry\"}").with(admin()))
                .andExpect(status().isNoContent());
        assertThat(emailed(email, "answer")).isEqualTo("We are sorry");
        assertThat(emailed(email, "replyTo")).isEqualTo(OPERATOR);
        mvc.perform(post(path + "/close").with(admin())).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/users/me/data").with(user(email)))
                .andExpect(jsonPath("$.messagesToUs[0].answer").value("We are sorry"));
    }

    private ResultActions search(String words) throws Exception {
        return mvc.perform(json(post("/api/v1/admin/search"), "{\"text\":\"%s\"}".formatted(words)).with(admin()));
    }

    private ResultActions step(String path, String reason, String password) throws Exception {
        return mvc.perform(json(post("/api/v1/admin/" + path), "{\"reason\":\"%s\",\"password\":\"%s\"}"
                .formatted(reason, password)).with(admin()));
    }

    private ResultActions tryLogin(String address, String password) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/login"), "{\"email\":\"%s\",\"password\":\"%s\"}"
                .formatted(address, password)));
    }

    private String login(String address) throws Exception {
        return "Bearer " + JsonPath.read(body(tryLogin(address, PASSWORD).andExpect(status().isOk())), "$.accessToken");
    }
}
