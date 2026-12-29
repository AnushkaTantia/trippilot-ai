package com.trippilot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.integration.MySqlTest;

import jakarta.servlet.http.Cookie;

class AccountIntegrationTest extends MySqlTest {

    private static final String PASSWORD = "TestPassword123!";

    @Autowired
    private JdbcClient jdbc;

    private String email;

    @BeforeEach
    void haveAnAccount() throws Exception {
        email = register();
    }

    // ---------------- Name and password ----------------

    @Test
    void aNameCanBeChangedButNotRemoved() throws Exception {
        mvc.perform(json(put("/api/v1/users/me"), "{\"firstName\":\" Asha \",\"lastName\":\"\"}").with(user(email)))
                .andExpect(jsonPath("$.firstName").value("Asha")).andExpect(jsonPath("$.lastName").value(""));
        mvc.perform(json(put("/api/v1/users/me"), "{\"firstName\":\"  \"}").with(user(email)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aNewPasswordNeedsTheOldOneAndSignsOutOtherDevices() throws Exception {
        String here = token(login(email, PASSWORD));
        ResultActions phone = login(email, PASSWORD);
        String change = "{\"current\":\"%s\",\"password\":\"NewPassword123!\"}";

        change(here, "password", change.formatted("WrongPassword1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("That is not your password."));
        change(here, "password", change.formatted(PASSWORD)).andExpect(status().isNoContent());

        me(here).andExpect(status().isOk());
        me(token(phone)).andExpect(status().isUnauthorized());
        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, "NewPassword123!").andExpect(status().isOk());
        mvc.perform(json(post("/api/v1/auth/account/password"), change.formatted(PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    // ---------------- Email address ----------------

    @Test
    void aNewAddressWorksOnceItsCodeIsTyped() throws Exception {
        ResultActions login = login(email, PASSWORD);
        String old = token(login);
        String wanted = "new-" + email;
        change(old, "email", emailRequest(wanted, "WrongPassword1")).andExpect(status().isBadRequest());
        change(old, "email", emailRequest(wanted.toUpperCase(), PASSWORD)).andExpect(status().isNoContent());
        login(email, PASSWORD).andExpect(status().isOk());

        change(old, "email/confirm", "{\"code\":\"12\"}").andExpect(status().isBadRequest());
        change(old, "email/confirm", "{\"code\":\"" + emailed(wanted, "code") + "\"}").andExpect(status().isNoContent());

        assertThat(emailed(email, "email")).as("the old mailbox is told").isEqualTo(wanted);
        login(email, PASSWORD).andExpect(status().isUnauthorized());
        login(wanted, PASSWORD).andExpect(status().isOk());
        // The page gets a new token by itself and goes on.
        me(old).andExpect(status().isUnauthorized());
        Cookie cookie = login.andReturn().getResponse().getCookie("trippilot_session");
        me(token(mvc.perform(post("/api/v1/auth/refresh").cookie(cookie))))
                .andExpect(jsonPath("$.email").value(wanted));
    }

    @Test
    void theAddressOfSomebodyElseCannotBeTaken() throws Exception {
        String other = register();
        String token = token(login(email, PASSWORD));
        change(token, "email", emailRequest(other, PASSWORD)).andExpect(status().isNoContent());
        assertThat(emailed(other, "code")).isEmpty();
        assertThat(emailed(other, "link")).endsWith("/forgot-password");
        change(token, "email", emailRequest(email, PASSWORD)).andExpect(status().isBadRequest());
    }

    // ---------------- A copy of the data ----------------

    @Test
    void theCopyHoldsWhatIsMineAndNothingOfOthers() throws Exception {
        int trip = approveTrip(email);
        String friend = join(trip, "EDITOR");
        comment(trip, email, "I packed the tent");
        comment(trip, friend, "A secret of my friend");
        expense(trip, email, 900);

        String data = body(mvc.perform(get("/api/v1/users/me/data").with(user(email))).andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("trippilot-my-data.json"))));

        assertThat(JsonPath.<String>read(data, "$.account[0].email")).isEqualTo(email);
        assertThat(JsonPath.<String>read(data, "$.trips[0].startDate")).isEqualTo("2027-02-10");
        assertThat(JsonPath.<List<Object>>read(data, "$.trips[0].plan")).hasSizeGreaterThan(5);
        assertThat(JsonPath.<List<String>>read(data, "$.comments[*].text")).containsExactly("I packed the tent");
        assertThat(JsonPath.<Double>read(data, "$.yourSharesOfCosts[0].amount")).isEqualTo(450.0);
        assertThat(data).doesNotContain(friend, "A secret of my friend", "password", "hash");
        mvc.perform(get("/api/v1/users/me/data")).andExpect(status().isUnauthorized());
    }

    // ---------------- Deleting the account ----------------

    @Test
    void nothingIsLeftOfSomebodyWhoTravelledAlone() throws Exception {
        int trip = approveTrip(email);
        String token = token(login(email, PASSWORD));
        Long id = userId(email);

        change(token, "delete", "{\"password\":\"WrongPassword1\"}").andExpect(status().isBadRequest());
        me(token).andExpect(status().isOk());
        change(token, "delete", "{\"password\":\"" + PASSWORD + "\"}").andExpect(status().isNoContent());

        me(token).andExpect(status().isUnauthorized());
        login(email, PASSWORD).andExpect(status().isUnauthorized());
        for (String table : List.of("trips", "trip_members", "planning_sessions", "login_sessions", "user_profiles",
                "consents")) {
            assertThat(count(table + " WHERE user_id = " + id)).as(table).isZero();
        }
        assertThat(count("users WHERE id = " + id)).isZero();
        assertThat(count("trips WHERE id = " + trip)).isZero();
        register(email, PASSWORD);
        login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void sharedTripsAndCostsStayForTheOthers() throws Exception {
        int trip = approveTrip(email);
        String viewer = join(trip, "VIEWER");
        String editor = join(trip, "EDITOR");
        expense(trip, email, 900);
        comment(trip, email, "See you there");
        String before = settlement(trip, editor);
        Long id = userId(email);

        change(token(login(email, PASSWORD)), "delete", "{\"password\":\"" + PASSWORD + "\"}")
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/trips/{id}/members", trip).with(user(editor)))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.you == true)].role").value("OWNER"));
        mvc.perform(get("/api/v1/trips/{id}", trip).with(user(viewer))).andExpect(status().isOk());
        assertThat(settlement(trip, editor)).as("everybody owes the same as before")
                .isEqualTo(before).isNotEqualTo("[]");
        String costs = body(mvc.perform(get("/api/v1/trips/{id}/expenses", trip).with(user(editor))));
        assertThat(costs).contains("Former member").doesNotContain(email);
        assertThat(count("trip_comments WHERE user_id = " + id)).isZero();
        assertThat(jdbc.sql("SELECT email FROM users WHERE id = ?").param(id).query(String.class).single())
                .isEqualTo("deleted-" + id + "@trippilot.invalid");
        assertThat(jdbc.sql("SELECT COUNT(*) FROM outbox_events WHERE event_key = ? AND payload ->> '$.type' = 'OwnerChanged'")
                .param("trip-" + trip).query(Integer.class).single()).isEqualTo(1);

        // The old address is free again, but opens nothing.
        register(email, PASSWORD);
        mvc.perform(get("/api/v1/trips/{id}", trip).with(user(email))).andExpect(status().isNotFound());
    }

    @Test
    void bookingsAreCancelledFirst() throws Exception {
        int trip = approveTrip(email);
        jdbc.sql("UPDATE trips SET status = 'BOOKED' WHERE id = ?").param(trip).update();
        change(token(login(email, PASSWORD)), "delete", "{\"password\":\"" + PASSWORD + "\"}")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("cancel the bookings")));
        login(email, PASSWORD).andExpect(status().isOk());
    }

    private String join(int trip, String role) throws Exception {
        String friend = UUID.randomUUID() + "@example.com";
        register(friend, PASSWORD);
        String invitation = JsonPath.read(body(mvc.perform(json(post("/api/v1/trips/{id}/invitations", trip),
                "{\"role\":\"" + role + "\"}").with(user(email)))), "$.token");
        mvc.perform(post("/api/v1/invitations/{token}/accept", invitation).with(user(friend)))
                .andExpect(status().isOk());
        return friend;
    }

    private void comment(int trip, String author, String text) throws Exception {
        mvc.perform(json(post("/api/v1/trips/{id}/comments", trip), "{\"text\":\"" + text + "\"}")
                .with(user(author))).andExpect(status().is2xxSuccessful());
    }

    private void expense(int trip, String payer, int amount) throws Exception {
        mvc.perform(json(post("/api/v1/trips/{id}/expenses", trip), "{\"title\":\"Tent\",\"amount\":" + amount + "}")
                .with(user(payer))).andExpect(status().is2xxSuccessful());
    }

    private String settlement(int trip, String reader) throws Exception {
        return JsonPath.<List<Object>>read(body(mvc.perform(get("/api/v1/trips/{id}/expenses", trip)
                .with(user(reader)))), "$.settlement[*].amount").toString();
    }

    private ResultActions login(String address, String password) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/login"),
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(address, password)));
    }

    private ResultActions change(String token, String what, String request) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/account/" + what), request)
                .header("Authorization", "Bearer " + token));
    }

    private ResultActions me(String token) throws Exception {
        return mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token));
    }

    private static String emailRequest(String address, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(address, password);
    }

    private static String token(ResultActions login) throws Exception {
        return JsonPath.read(body(login), "$.accessToken");
    }

    private Long userId(String address) {
        return jdbc.sql("SELECT id FROM users WHERE email = ?").param(address).query(Long.class).single();
    }

    private int count(String rows) {
        return jdbc.sql("SELECT COUNT(*) FROM " + rows).query(Integer.class).single();
    }
}
