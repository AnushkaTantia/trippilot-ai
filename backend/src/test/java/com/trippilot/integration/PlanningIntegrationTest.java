package com.trippilot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;

class PlanningIntegrationTest extends MySqlTest {

    private String owner;

    @BeforeEach
    void setUp() throws Exception {
        owner = register();
    }

    @Test
    void approvingAPlanCreatesATripWithBookableOffers() throws Exception {
        int session = createPlan(owner);

        String approved = mvc.perform(post("/api/v1/planning/sessions/{id}/approve", session).with(user(owner)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int trip = JsonPath.read(approved, "$.tripId");

        mvc.perform(get("/api/v1/trips/{id}", trip).with(user(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destination").value("Kochi"));
        mvc.perform(get("/api/v1/trips/{id}/itinerary", trip).with(user(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generationSource").value("TRIPPILOT"))
                .andExpect(jsonPath("$.days", hasSize(6)))
                .andExpect(jsonPath("$.days[0].items[0].travelOfferId", greaterThan(0)));

        mvc.perform(post("/api/v1/planning/sessions/{id}/approve", session).with(user(owner)))
                .andExpect(status().isConflict());
    }

    @Test
    void otherUsersCannotSeeOrApproveAPlanOrTrip() throws Exception {
        int session = createPlan(owner);
        String stranger = register();

        mvc.perform(get("/api/v1/planning/sessions/{id}", session).with(user(stranger)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/planning/sessions/{id}/approve", session).with(user(stranger)))
                .andExpect(status().isNotFound());

        int trip = JsonPath.read(mvc.perform(post("/api/v1/planning/sessions/{id}/approve", session)
                .with(user(owner))).andReturn().getResponse().getContentAsString(), "$.tripId");
        mvc.perform(get("/api/v1/trips/{id}/itinerary", trip).with(user(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    void chatWithoutAnAiKeyExplainsWhatToDoInstead() throws Exception {
        mvc.perform(json(post("/api/v1/planning/sessions/{id}/messages", createPlan(owner)),
                "{\"content\":\"Make it cheaper\"}").with(user(owner)))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void preferencesAreSavedAndValidated() throws Exception {
        mvc.perform(json(put("/api/v1/users/me/preferences"),
                "{\"preferredTransport\":\"TRAIN\",\"dietary\":[\"Vegetarian\"]}").with(user(owner)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/me/preferences").with(user(owner)))
                .andExpect(jsonPath("$.preferredTransport").value("TRAIN"))
                .andExpect(jsonPath("$.dietary[0]").value("Vegetarian"));
        mvc.perform(json(put("/api/v1/users/me/preferences"), "{\"preferredTransport\":\"ROCKET\"}")
                .with(user(owner)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void visitorsCanLookAroundButNotUseTheChatOrSeeTrips() throws Exception {
        assertThat(body(mvc.perform(get("/api/v1/destinations/towns").param("text", "Pur"))
                .andExpect(status().isOk()))).contains("Puri, Odisha");
        mvc.perform(get("/api/v1/destinations/search").param("query", "Puri")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/planning/status")).andExpect(status().isOk());
        for (String path : List.of("/api/v1/planning/sessions", "/api/v1/trips", "/api/v1/users/me")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        mvc.perform(json(post("/api/v1/planning/sessions"), "{\"content\":\"Goa\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/v1/planning/plans"), PLAN)).andExpect(status().isUnauthorized());
    }

    @Test
    void sightsAreShownEvenWithoutPhotos() throws Exception {
        String email = register();
        String town = JsonPath.read(body(mvc.perform(get("/api/v1/destinations/search").param("query", "Puri")
                .with(user(email))).andExpect(status().isOk())), "$[0].placeId");
        assertThat(body(mvc.perform(get("/api/v1/destinations/places").param("placeId", town).with(user(email)))
                .andExpect(status().isOk()))).contains("Konark Sun Temple");
        mvc.perform(get("/api/v1/destinations/photos").param("placeId", town).param("town", "Puri")
                .with(user(email))).andExpect(status().isOk()).andExpect(content().json("{}"));
        mvc.perform(get("/api/v1/destinations/photos").param("placeId", town).param("town", "")
                .with(user(email))).andExpect(status().isBadRequest());
    }
}
