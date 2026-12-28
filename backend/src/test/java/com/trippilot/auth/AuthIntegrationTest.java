package com.trippilot.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.auth.service.AuthService;
import com.trippilot.integration.MySqlTest;

import jakarta.servlet.http.Cookie;

class AuthIntegrationTest extends MySqlTest {

    private static final String PASSWORD = "TestPassword123!";

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private AuthService auth;

    private final String email = UUID.randomUUID() + "@example.com";

    // ---------------- A new account ----------------

    @Test
    void anAccountExistsOnceTheCodeIsTyped() throws Exception {
        String id = askForAccount(email.toUpperCase(), PASSWORD);
        login(PASSWORD, true).andExpect(status().isUnauthorized());
        String code = emailed(email, "code");
        assertThat(code).matches("\\d{6}");

        ResultActions confirmed = confirm(id, code.substring(0, 3) + " " + code.substring(3))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.email").value(email));
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + accessToken(confirmed)))
                .andExpect(jsonPath("$.firstName").value("Test"));
        assertThat(cookie(confirmed)).isNotNull();
        confirm(id, code).andExpect(status().isBadRequest());
        login(PASSWORD, true).andExpect(status().isOk());
    }

    @Test
    void codesCannotBeGuessed() throws Exception {
        String id = askForAccount(email, PASSWORD);
        String code = emailed(email, "code");
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int guess = 0; guess < 5; guess++) {
            confirm(id, wrong).andExpect(status().isBadRequest());
        }
        confirm(id, code).andExpect(status().isBadRequest());

        mvc.perform(post("/api/v1/auth/register/{id}/code", id)).andExpect(status().isAccepted());
        confirm(id, emailed(email, "code")).andExpect(status().isCreated());
    }

    @Test
    void aCodeOnlyWorksForItsOwnForm() throws Exception {
        String mine = askForAccount(email, PASSWORD);
        String myCode = emailed(email, "code");
        // Somebody else fills in my address with a password of their own.
        String theirs = askForAccount(email, "AnotherPassword1");
        if (!emailed(email, "code").equals(myCode)) {
            confirm(theirs, myCode).andExpect(status().isBadRequest());
        }
        confirm(mine, myCode).andExpect(status().isCreated());
        login(PASSWORD, true).andExpect(status().isOk());
        confirm(theirs, emailed(email, "code")).andExpect(status().isConflict());
        login("AnotherPassword1", true).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyTheMailboxLearnsThatAnAccountExists() throws Exception {
        register(email, PASSWORD);

        String id = askForAccount(email, "AnotherPassword1");
        assertThat(id).hasSize(36);
        assertThat(emailed(email, "code")).isEmpty();
        assertThat(emailed(email, "link")).endsWith("/forgot-password");
        mvc.perform(post("/api/v1/auth/register/{id}/code", id)).andExpect(status().isAccepted());

        String unknown = body(login("someone-" + email, PASSWORD, true).andExpect(status().isUnauthorized()));
        String wrong = body(login("WrongPassword1", true).andExpect(status().isUnauthorized()));
        assertThat(JsonPath.<String>read(unknown, "$.detail")).isEqualTo(JsonPath.<String>read(wrong, "$.detail"));

        forgot(email).andExpect(status().isAccepted());
        forgot("someone-" + email).andExpect(status().isAccepted());
        assertThat(emailed("someone-" + email, "link")).isEmpty();
    }

    @Test
    void nobodyGetsTooManyEmails() throws Exception {
        for (int i = 0; i < 5; i++) {
            forgot(email).andExpect(status().isAccepted());
        }
        forgot(email).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.detail").exists());
    }

    // ---------------- Staying signed in ----------------

    @Test
    void theCookieIsSafeAndKeepsPeopleSignedIn() throws Exception {
        register(email, PASSWORD);
        ResultActions remembered = login(PASSWORD, true).andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/v1/auth")));
        assertThat(cookie(remembered).getMaxAge()).isEqualTo(60 * 24 * 3600);
        assertThat(cookie(login(PASSWORD, false)).getMaxAge()).as("ends with the browser").isEqualTo(-1);

        Cookie first = cookie(remembered);
        Cookie second = cookie(refresh(first).andExpect(status().isOk()));
        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        assertThat(cookie(refresh(first).andExpect(status().isOk())).getValue())
                .as("a second tab gets the same").isEqualTo(second.getValue());
        refresh(second).andExpect(status().isOk());
        refresh(null).andExpect(status().isUnauthorized());
    }

    @Test
    void aCopiedCookieEndsTheLogin() throws Exception {
        register(email, PASSWORD);
        Cookie stolen = cookie(login(PASSWORD, true));
        Cookie mine = cookie(refresh(stolen));
        jdbc.sql("UPDATE login_sessions SET renewed_at = renewed_at - INTERVAL 6 MINUTE").update();

        assertThat(cookie(refresh(stolen).andExpect(status().isUnauthorized())).getMaxAge()).isZero();
        refresh(mine).andExpect(status().isUnauthorized());
    }

    @Test
    void signingOutEndsTheLoginOnTheServer() throws Exception {
        register(email, PASSWORD);
        Cookie cookie = cookie(login(PASSWORD, true));
        ResultActions out = mvc.perform(post("/api/v1/auth/logout").cookie(cookie)).andExpect(status().isNoContent());
        assertThat(cookie(out).getMaxAge()).isZero();
        refresh(cookie).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void otherDevicesCanBeSignedOut() throws Exception {
        register(email, PASSWORD);
        ResultActions here = login(PASSWORD, true);
        ResultActions phone = login(PASSWORD, true);
        String token = "Bearer " + accessToken(here);
        String list = body(mvc.perform(get("/api/v1/auth/sessions").header("Authorization", token))
                .andExpect(jsonPath("$", hasSize(3))).andExpect(jsonPath("$[0].current").value(true))
                .andExpect(jsonPath("$[1].current").value(false)));

        // Nobody can end the login of somebody else.
        String stranger = register();
        Integer mine = JsonPath.read(list, "$[0].id");
        mvc.perform(delete("/api/v1/auth/sessions/{id}", mine).with(user(stranger))).andExpect(status().isNoContent());
        refresh(cookie(here)).andExpect(status().isOk());

        mvc.perform(delete("/api/v1/auth/sessions").header("Authorization", token)).andExpect(status().isNoContent());
        refresh(cookie(phone)).andExpect(status().isUnauthorized());
        refresh(cookie(here)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/sessions")).andExpect(status().isUnauthorized());
    }

    @Test
    void oldLoginsAndFormsAreDeleted() throws Exception {
        register(email, PASSWORD);
        Cookie cookie = cookie(login(PASSWORD, true));
        jdbc.sql("UPDATE login_sessions SET expires_at = '2020-01-01'").update();
        refresh(cookie).andExpect(status().isUnauthorized());
        auth.deleteExpired();
        assertThat(jdbc.sql("SELECT COUNT(*) FROM login_sessions").query(Integer.class).single()).isZero();
    }

    // ---------------- A forgotten password ----------------

    @Test
    void aNewPasswordWorksOnceAndSignsOutEverywhereElse() throws Exception {
        register(email, PASSWORD);
        Cookie before = cookie(login(PASSWORD, true));
        forgot(email);
        String link = emailed(email, "link");
        assertThat(link).startsWith("http://localhost:5173/reset-password#");
        String token = link.substring(link.indexOf('#') + 1);

        reset(token, "short").andExpect(status().isBadRequest());
        ResultActions done = reset(token, "NewPassword123!").andExpect(status().isOk());
        refresh(cookie(done)).andExpect(status().isOk());
        refresh(before).andExpect(status().isUnauthorized());
        login(PASSWORD, true).andExpect(status().isUnauthorized());
        login("NewPassword123!", true).andExpect(status().isOk());
        reset(token, "ThirdPassword123!").andExpect(status().isBadRequest());
        assertThat(jdbc.sql("""
                SELECT payload ->> '$.type' FROM outbox_events WHERE topic = 'account.events'
                AND payload ->> '$.recipients[0].email' = ? ORDER BY id DESC LIMIT 1""").param(email)
                .query(String.class).single()).isEqualTo("PasswordChanged");
    }

    @Test
    void anOldLinkDoesNotWork() throws Exception {
        register(email, PASSWORD);
        forgot(email);
        jdbc.sql("UPDATE password_resets SET expires_at = '2020-01-01'").update();
        String link = emailed(email, "link");
        reset(link.substring(link.indexOf('#') + 1), "NewPassword123!").andExpect(status().isBadRequest());
        login(PASSWORD, true).andExpect(status().isOk());
    }

    @Test
    void onlyOurWebsiteMaySendTheCookie() throws Exception {
        mvc.perform(options("/api/v1/auth/refresh").header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "POST")).andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(options("/api/v1/auth/refresh").header("Origin", "http://evil.example")
                .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }

    private ResultActions confirm(String id, String code) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/register/{id}/confirm", id), "{\"code\":\"" + code + "\"}"));
    }

    private ResultActions login(String password, boolean remember) throws Exception {
        return login(email, password, remember);
    }

    private ResultActions login(String address, String password, boolean remember) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/login"), """
                {"email":"%s","password":"%s","remember":%s}""".formatted(address, password, remember)));
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mvc.perform(cookie == null ? post("/api/v1/auth/refresh") : post("/api/v1/auth/refresh").cookie(cookie));
    }

    private ResultActions forgot(String address) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/password/forgot"), "{\"email\":\"" + address + "\"}"));
    }

    private ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(json(post("/api/v1/auth/password/reset"), """
                {"token":"%s","password":"%s"}""".formatted(token, password)));
    }

    private static Cookie cookie(ResultActions result) {
        return result.andReturn().getResponse().getCookie("trippilot_session");
    }

    private static String accessToken(ResultActions result) throws Exception {
        return JsonPath.read(body(result), "$.accessToken");
    }
}
