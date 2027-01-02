package com.trippilot.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.integration.MySqlTest;

class GroupIntegrationTest extends MySqlTest {

    private String owner;
    private String friend;
    private int trip;

    @BeforeEach
    void planATrip() throws Exception {
        owner = register();
        friend = register();
        trip = approveTrip(owner);
    }

    @Test
    void anInvitationGivesExactlyTheOfferedRole() throws Exception {
        mvc.perform(get("/api/v1/trips/{id}", trip).with(user(friend))).andExpect(status().isNotFound());

        join(friend, "VIEWER");
        mvc.perform(get("/api/v1/trips/{id}", trip).with(user(friend))).andExpect(status().isOk());
        // Viewers cannot change the plan, invite, pay or delete.
        mvc.perform(post("/api/v1/planning/trips/{id}/sessions", trip).with(user(friend)))
                .andExpect(status().isNotFound());
        mvc.perform(json(post("/api/v1/trips/{id}/invitations", trip), "{\"role\":\"EDITOR\"}").with(user(friend)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/trips/{id}/checkouts", trip).header("Idempotency-Key", "k").with(user(friend)))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/trips/{id}", trip).with(user(friend))).andExpect(status().isNotFound());
    }

    @Test
    void ownershipCannotBeGivenAwayAndUnknownLinksDoNothing() throws Exception {
        mvc.perform(json(post("/api/v1/trips/{id}/invitations", trip), "{\"role\":\"OWNER\"}").with(user(owner)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/invitations/guess/accept").with(user(friend))).andExpect(status().isNotFound());
    }

    @Test
    void aRemovedMemberCannotComeBackWithTheOldLink() throws Exception {
        String token = join(friend, "EDITOR");
        int friendId = JsonPath.read(body(mvc.perform(get("/api/v1/trips/{id}/members", trip).with(user(owner)))),
                "$[1].userId");
        mvc.perform(delete("/api/v1/trips/{id}/members/{user}", trip, friendId).with(user(owner)))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/invitations/{token}/accept", token).with(user(friend)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/trips/{id}", trip).with(user(friend))).andExpect(status().isNotFound());
    }

    @Test
    void membersVoteCommentAndShareCosts() throws Exception {
        join(friend, "VIEWER");
        int item = JsonPath.read(body(mvc.perform(get("/api/v1/trips/{id}/itinerary", trip).with(user(owner)))),
                "$.days[0].items[0].id");
        for (int value : new int[] {1, -1}) {
            mvc.perform(json(put("/api/v1/trips/{id}/items/{item}/vote", trip, item), "{\"value\":" + value + "}")
                    .with(user(friend))).andExpect(status().isNoContent());
        }
        mvc.perform(get("/api/v1/trips/{id}/votes", trip).with(user(owner)))
                .andExpect(jsonPath("$[0].up").value(0)).andExpect(jsonPath("$[0].down").value(1))
                .andExpect(jsonPath("$[0].mine").value(0));

        mvc.perform(json(post("/api/v1/trips/{id}/comments", trip), "{\"text\":\"Looks great\"}")
                .with(user(friend))).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/trips/{id}/comments", trip).with(user(owner)))
                .andExpect(jsonPath("$[0].text").value("Looks great"));

        mvc.perform(json(post("/api/v1/trips/{id}/expenses", trip), "{\"title\":\"Boat\",\"amount\":500.01}")
                .with(user(friend))).andExpect(status().isCreated());
        mvc.perform(get("/api/v1/trips/{id}/expenses", trip).with(user(owner)))
                .andExpect(jsonPath("$.total").value(500.01))
                .andExpect(jsonPath("$.settlement.length()").value(1))
                .andExpect(jsonPath("$.settlement[0].amount").value(250.01));
        mvc.perform(json(post("/api/v1/trips/{id}/expenses", trip),
                "{\"title\":\"Boat\",\"amount\":5,\"sharedBy\":[999999]}").with(user(friend)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anExistingTripCanBeChangedThroughANewPlan() throws Exception {
        int session = JsonPath.read(body(mvc.perform(post("/api/v1/planning/trips/{id}/sessions", trip)
                .with(user(owner))).andExpect(status().isCreated())), "$.id");
        int changed = JsonPath.read(body(mvc.perform(post("/api/v1/planning/sessions/{id}/approve", session)
                .with(user(owner))).andExpect(status().isCreated())), "$.tripId");

        assertThat(changed).isEqualTo(trip);
        mvc.perform(get("/api/v1/trips/{id}/itinerary", trip).with(user(owner)))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void theMcpServerNeedsALoginAndOnlySharesPlanningTools() throws Exception {
        String request = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\",\"params\":{}}";
        mvc.perform(json(post("/mcp"), request).header("Accept", "application/json, text/event-stream"))
                .andExpect(status().isUnauthorized());

        String tools = body(mvc.perform(json(post("/mcp"), request)
                .header("Accept", "application/json, text/event-stream").with(user(owner)))
                .andExpect(status().isOk()));
        assertThat(tools).contains("build_plan", "compare_destinations").doesNotContain("get_my_preferences");
    }

    @Test
    void earlierCostsAreSharedOnlyWhenSomebodySaysSo() throws Exception {
        cost(owner, "Train", 900);
        cost(owner, "Lunch", 100);
        join(friend, "EDITOR");
        String third = register();
        cost(friend, "Boat", 300);
        join(third, "VIEWER");

        // Nothing changes by itself: each of the two who shared the boat pays 150, the owner all of the rest.
        assertThat(owes(friend)).isEqualTo(150.0);
        String view = newcomers(owner);
        assertThat(JsonPath.<List<String>>read(view, "$[*].costs.length()").toString()).isEqualTo("[2,3]");
        assertThat(JsonPath.<List<Boolean>>read(view, "$[*].decided")).containsExactly(false, false);
        assertThat(JsonPath.<List<Boolean>>read(view, "$[1].costs[*].suggested")).containsOnly(true);
        // Nobody decides about themselves. The friend paid for the boat, which the third person may share.
        assertThat(JsonPath.<List<Object>>read(newcomers(friend), "$[*].userId")).hasSize(1);
        assertThat(newcomers(third)).isEqualTo("[]");

        int friendId = JsonPath.read(view, "$[0].userId");
        int train = JsonPath.read(view, "$[0].costs[0].id");
        share(owner, friendId, "[" + train + "]").andExpect(status().isNoContent());
        share(owner, friendId, "[" + train + "]").andExpect(status().isNoContent());
        view = newcomers(owner);
        assertThat(JsonPath.<Boolean>read(view, "$[0].decided")).isTrue();
        assertThat(JsonPath.<List<Boolean>>read(view, "$[0].costs[*].shared")).containsExactly(true, false);
        assertThat(JsonPath.<Integer>read(view, "$[0].costs[0].people")).isEqualTo(2);
        // 150 for the boat to the friend, 450 for the train from the friend
        assertThat(owes(friend)).isEqualTo(300.0);

        // A mistake can be undone.
        share(owner, friendId, "[]").andExpect(status().isNoContent());
        assertThat(owes(friend)).isEqualTo(150.0);

        share(friend, friendId, "[]").andExpect(status().isNotFound());
        share(third, friendId, "[]").andExpect(status().isNotFound());
        share(owner, friendId, "[999999]").andExpect(status().isBadRequest());
    }

    @Test
    void nobodyIsAskedWithoutEarlierCosts() throws Exception {
        join(friend, "EDITOR");
        cost(owner, "Train", 900);
        assertThat(newcomers(owner)).isEqualTo("[]");
    }

    private void cost(String email, String title, int amount) throws Exception {
        mvc.perform(json(post("/api/v1/trips/{id}/expenses", trip), "{\"title\":\"%s\",\"amount\":%d}"
                .formatted(title, amount)).with(user(email))).andExpect(status().isCreated());
    }

    private String newcomers(String email) throws Exception {
        return body(mvc.perform(get("/api/v1/trips/{id}/newcomers", trip).with(user(email))).andExpect(status().isOk()));
    }

    private ResultActions share(String email, int userId, String costs) throws Exception {
        return mvc.perform(json(put("/api/v1/trips/{id}/newcomers/{user}/earlier-costs", trip, userId),
                "{\"shared\":" + costs + "}").with(user(email)));
    }

    /** All payments that would settle the trip, added up */
    private double owes(String email) throws Exception {
        return JsonPath.<List<Number>>read(body(mvc.perform(get("/api/v1/trips/{id}/expenses", trip)
                .with(user(email)))), "$.settlement[*].amount").stream().mapToDouble(Number::doubleValue).sum();
    }

    private String join(String email, String role) throws Exception {
        String token = JsonPath.read(body(mvc.perform(json(post("/api/v1/trips/{id}/invitations", trip),
                "{\"role\":\"" + role + "\"}").with(user(owner))).andExpect(status().isCreated())), "$.token");
        mvc.perform(post("/api/v1/invitations/{token}/accept", token).with(user(email))).andExpect(status().isOk());
        return token;
    }
}
