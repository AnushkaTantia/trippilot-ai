package com.trippilot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.planning.service.GuestPlanService;

/** Somebody plans without an account and saves the plan after signing up. */
class GuestPlanIntegrationTest extends MySqlTest {

    private static final String PLANS = "/api/v1/planning/guest-plans";

    @Autowired
    private JdbcTemplate database;

    @Autowired
    private GuestPlanService service;

    private String plan() throws Exception {
        return JsonPath.read(body(mvc.perform(json(post(PLANS), PLAN)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.plan.destination.name").value("Kochi"))), "$.key");
    }

    @Test
    void aVisitorPlansSignsUpAndSaves() throws Exception {
        String key = plan();
        mvc.perform(get(PLANS + "/{key}", key)).andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.total").isNumber());
        mvc.perform(post(PLANS + "/{key}/claim", key)).andExpect(status().isUnauthorized());

        String email = register();
        int session = claim(key, email);
        int trip = JsonPath.read(body(mvc.perform(post("/api/v1/planning/sessions/{id}/approve", session)
                .with(user(email))).andExpect(status().isCreated())), "$.tripId");
        mvc.perform(get("/api/v1/trips/{id}/itinerary", trip).with(user(email))).andExpect(status().isOk())
                .andExpect(jsonPath("$.days[0].items[0].travelOfferId").isNumber());

        // A second click, or a page that is loaded again, finds the same plan.
        assertThat(claim(key, email)).isEqualTo(session);
    }

    @Test
    void aPlanBelongsToTheFirstAccountThatTakesIt() throws Exception {
        String key = plan();
        claim(key, register());

        mvc.perform(post(PLANS + "/{key}/claim", key).with(user(register()))).andExpect(status().isNotFound());
        mvc.perform(get(PLANS + "/{key}", key)).andExpect(status().isNotFound());
    }

    @Test
    void plansAreDeletedAfterAWeek() throws Exception {
        String old = plan();
        String fresh = plan();
        database.update("UPDATE guest_plans SET expires_at = '2020-01-01' WHERE id = ?", old);

        mvc.perform(get(PLANS + "/{key}", old)).andExpect(status().isNotFound());
        mvc.perform(post(PLANS + "/{key}/claim", old).with(user(register()))).andExpect(status().isNotFound());
        service.deleteExpired();
        assertThat(database.queryForList("SELECT id FROM guest_plans WHERE id IN (?, ?)", String.class, old, fresh))
                .containsExactly(fresh);
    }

    @Test
    void wrongAnswersAndUnknownPlansAreExplained() throws Exception {
        mvc.perform(json(post(PLANS), "{\"origin\":\"\",\"destination\":\"Kochi\",\"travelers\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(PLANS + "/{key}", UUID.randomUUID())).andExpect(status().isNotFound());
        mvc.perform(get(PLANS + "/{key}", "x".repeat(300))).andExpect(status().isNotFound());
    }

    private int claim(String key, String email) throws Exception {
        return JsonPath.read(body(mvc.perform(post(PLANS + "/{key}/claim", key).with(user(email)))
                .andExpect(status().isOk())), "$.id");
    }
}
