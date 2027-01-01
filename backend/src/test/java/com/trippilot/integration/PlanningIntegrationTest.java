package com.trippilot.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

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
                .andExpect(jsonPath("$.taxes", greaterThan(100.0)))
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
                "{\"preferredTransport\":\"BUS\",\"dietary\":[\"Vegetarian\"]}").with(user(owner)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/me/preferences").with(user(owner)))
                .andExpect(jsonPath("$.preferredTransport").value("BUS"))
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
    void aPlanTellsItsStepsWhileItIsMade() throws Exception {
        String events = events(PLAN, owner);
        assertThat(events.lines().filter(line -> line.startsWith("event:"))).containsExactly(
                "event:step", "event:step", "event:step", "event:step", "event:step", "event:done");
        assertThat(events).containsSubsequence("data:TOWNS", "data:HOTELS", "data:SIGHTS", "data:TRAVEL",
                "data:COSTS", "\"title\":\"Bhubaneswar to Kochi, 6 days\"");
        // The plan is kept, exactly as without the steps.
        int id = JsonPath.read(events.substring(events.lastIndexOf("data:") + 5), "$.id");
        mvc.perform(get("/api/v1/planning/sessions/{id}", id).with(user(owner))).andExpect(status().isOk());
    }

    @Test
    void aPlanThatCannotBeMadeSaysWhy() throws Exception {
        assertThat(events(PLAN.replace("Kochi", "Nowhere"), owner))
                .contains("event:error", "We could not find \"Nowhere\" in India").doesNotContain("event:done");
    }

    private String events(String plan, String email) throws Exception {
        MvcResult started = mvc.perform(json(post("/api/v1/planning/plans"), plan)
                .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_PROBLEM_JSON).with(user(email)))
                .andExpect(request().asyncStarted()).andReturn();
        started.getAsyncResult(20_000);
        return started.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void sightsAreShownEvenWithoutPhotos() throws Exception {
        String email = register();
        String town = JsonPath.read(body(mvc.perform(get("/api/v1/destinations/search").param("query", "Puri")
                .with(user(email))).andExpect(status().isOk())), "$[0].placeId");
        assertThat(body(mvc.perform(get("/api/v1/destinations/places").param("placeId", town).with(user(email)))
                .andExpect(status().isOk()))).contains("Konark Sun Temple");
        // Visitors see the photos in their plans too.
        String sights = "[{\"id\":\"1\",\"name\":\"Konark Sun Temple\",\"latitude\":%s,\"longitude\":86.09}]";
        String question = "{\"town\":\"%s\",\"sights\":%s}";
        mvc.perform(json(post("/api/v1/destinations/photos"), question.formatted("Puri", sights.formatted(19.88))))
                .andExpect(status().isOk()).andExpect(content().json("{}"));
        for (String wrong : List.of(question.formatted("", sights.formatted(19.88)),
                question.formatted("Puri", "[]"), question.formatted("Puri", "[null]"),
                question.formatted("Puri", sights.formatted(120)))) {
            mvc.perform(json(post("/api/v1/destinations/photos"), wrong)).andExpect(status().isBadRequest());
        }
    }
}
