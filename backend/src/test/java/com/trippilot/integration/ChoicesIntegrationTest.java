package com.trippilot.integration;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;

/** Somebody compares what is possible, chooses, and saves the trip with it. */
class ChoicesIntegrationTest extends MySqlTest {

    private static final String GUEST_PLANS = "/api/v1/planning/guest-plans";
    private static final String SESSIONS = "/api/v1/planning/sessions";

    private static String trainIn(String options) {
        List<String> keys = JsonPath.read(options, "$.outbound[?(@.type == 'TRAIN')].fares[1].key");
        return keys.getFirst();
    }

    @Test
    void aVisitorComparesAndChooses() throws Exception {
        String key = JsonPath.read(body(mvc.perform(json(post(GUEST_PLANS), PLAN))
                .andExpect(status().isCreated())), "$.key");
        String train = trainIn(body(mvc.perform(get(GUEST_PLANS + "/{key}/options", key)).andExpect(status().isOk())
                .andExpect(jsonPath("$.hotels[0].chosen").value(true))));

        mvc.perform(json(put(GUEST_PLANS + "/{key}/choices", key), "{\"outbound\":\"%s\"}".formatted(train)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value(key))
                .andExpect(jsonPath("$.plan.request.choices.outbound").value(train));

        // The choice is still there after signing up.
        String email = register();
        mvc.perform(post(GUEST_PLANS + "/{key}/claim", key).with(user(email))).andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.request.choices.outbound").value(train));
        mvc.perform(json(put(GUEST_PLANS + "/{key}/choices", key), "{}")).andExpect(status().isNotFound());
    }

    @Test
    void whatPeopleHaveAlreadyIsNotOnTheBookingList() throws Exception {
        String email = register();
        int session = createPlan(email);
        mvc.perform(json(put(SESSIONS + "/{id}/choices", session), """
                {"outbound":"OWN","arriveAt":"2027-02-10T18:00:00","hotel":"OWN","skip":["CABS"]}""")
                .with(user(email))).andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.days[0].items[0].title").value("Your own way to Kochi"));

        int trip = JsonPath.read(body(mvc.perform(post(SESSIONS + "/{id}/approve", session).with(user(email)))
                .andExpect(status().isCreated())), "$.tripId");
        mvc.perform(get("/api/v1/trips/{id}/own-bookings", trip).with(user(email))).andExpect(status().isOk())
                .andExpect(jsonPath("$.toBook[?(@.ahead == true)].type", contains("FLIGHT")))
                .andExpect(jsonPath("$.toBook[*].type", not(hasItem("HOTEL"))))
                .andExpect(jsonPath("$.toBook[*].type", not(hasItem("CAB"))));

        // New prices do not bring them back.
        mvc.perform(post("/api/v1/planning/trips/{id}/refresh-prices", trip).with(user(email)))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(get("/api/v1/trips/{id}/own-bookings", trip).with(user(email)))
                .andExpect(jsonPath("$.toBook[*].type", not(hasItem("HOTEL"))));

        // The plan is a trip now. It is changed there.
        mvc.perform(get(SESSIONS + "/{id}/options", session).with(user(email))).andExpect(status().isConflict());
        mvc.perform(json(put(SESSIONS + "/{id}/choices", session), "{}").with(user(email)))
                .andExpect(status().isConflict());
    }

    @Test
    void plansOfOthersCannotBeChanged() throws Exception {
        int session = createPlan(register());
        String stranger = register();

        mvc.perform(get(SESSIONS + "/{id}/options", session)).andExpect(status().isUnauthorized());
        mvc.perform(get(SESSIONS + "/{id}/options", session).with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(json(put(SESSIONS + "/{id}/choices", session), "{}").with(user(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongChoicesAreExplained() throws Exception {
        String email = register();
        int session = createPlan(email);

        mvc.perform(json(put(SESSIONS + "/{id}/choices", session),
                "{\"outbound\":\"OWN\",\"arriveAt\":\"2027-03-01T10:00:00\"}").with(user(email)))
                .andExpect(status().isBadRequest());
        mvc.perform(json(put(SESSIONS + "/{id}/choices", session), "{\"skip\":[null]}").with(user(email)))
                .andExpect(status().isBadRequest());
        mvc.perform(json(put(SESSIONS + "/{id}/choices", session), "{\"hotel\":\"%s\"}".formatted("x".repeat(121)))
                .with(user(email))).andExpect(status().isBadRequest());
        mvc.perform(get(SESSIONS + "/{id}/options", session).with(user(email))).andExpect(status().isOk())
                .andExpect(jsonPath("$.outbound[*].type", containsInAnyOrder("FLIGHT", "TRAIN")));
    }
}
