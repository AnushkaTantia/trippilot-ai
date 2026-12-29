package com.trippilot.traveller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.integration.MySqlTest;

class TravellerIntegrationTest extends MySqlTest {

    private static final String MINE = "/api/v1/users/me/travellers";
    private static final String ON_TRIP = "/api/v1/trips/{trip}/travellers";

    @Autowired
    private JdbcClient jdbc;

    private String owner;

    @BeforeEach
    void createAccount() throws Exception {
        owner = register();
    }

    @Test
    void savesChangesAndDeletesPeople() throws Exception {
        int id = save(owner, "  Meera   D'Souza ", "1960-05-01");
        mvc.perform(get(MINE).with(user(owner))).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Meera D'Souza"))
                .andExpect(jsonPath("$[0].birthDate").value("1960-05-01"))
                .andExpect(jsonPath("$[0].berth").value("LOWER")).andExpect(jsonPath("$[0].meal").isEmpty());

        mvc.perform(json(put(MINE + "/{id}", id), """
                {"name":"Meera D'Souza","birthDate":"1960-05-01","gender":"FEMALE","seat":"AISLE","meal":"JAIN",
                 "allowed":true}""").with(user(owner))).andExpect(status().isNoContent());
        mvc.perform(get(MINE).with(user(owner))).andExpect(jsonPath("$[0].berth").isEmpty())
                .andExpect(jsonPath("$[0].seat").value("AISLE")).andExpect(jsonPath("$[0].meal").value("JAIN"));

        mvc.perform(delete(MINE + "/{id}", id).with(user(owner))).andExpect(status().isNoContent());
        mvc.perform(get(MINE).with(user(owner))).andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @CsvSource({"Ravi 1234 5678 9012, 1990-01-01, true", "Ravi, 2027-01-02, true", "Ravi, 1890-01-01, true",
            "Ravi, 1990-01-01, false", "' ', 1990-01-01, true"})
    void refusesWhatCannotBeRight(String name, String birthDate, boolean allowed) throws Exception {
        add(owner, name, birthDate, allowed).andExpect(status().isBadRequest());
        mvc.perform(get(MINE).with(user(owner))).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void nobodyElseCanSeeOrChangeThem() throws Exception {
        int id = save(owner, "Ravi Kumar", "1990-01-01");
        String stranger = register();
        int theirTrip = approveTrip(stranger);

        mvc.perform(get(MINE).with(user(stranger))).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(delete(MINE + "/{id}", id).with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(put(ON_TRIP + "/{id}", theirTrip, id).with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(get(ON_TRIP, approveTrip(owner)).with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(get(MINE)).andExpect(status().isUnauthorized());
    }

    @Test
    void knowsWhoComesAlongAndHowOldTheyAreThen() throws Exception {
        int trip = approveTrip(owner);
        // Has a birthday between today and the first day of the trip
        int first = save(owner, "Asha Rao", "2015-02-10");
        int second = save(owner, "Ravi Rao", "1985-02-11");
        int third = save(owner, "Meera Rao", "1955-01-01");
        come(owner, trip, first).andExpect(status().isNoContent());
        come(owner, trip, first).andExpect(status().isNoContent());
        come(owner, trip, second).andExpect(status().isNoContent());
        come(owner, trip, third).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("planned for 2 people")));

        mvc.perform(get(ON_TRIP, trip).with(user(owner))).andExpect(jsonPath("$.places").value(2))
                .andExpect(jsonPath("$.travellers", hasSize(2))).andExpect(jsonPath("$.travellers[0].age").value(12))
                .andExpect(jsonPath("$.travellers[1].age").value(41))
                .andExpect(jsonPath("$.travellers[0].savedBy").value("Test"));

        mvc.perform(delete(ON_TRIP + "/{id}", trip, first).with(user(owner))).andExpect(status().isNoContent());
        mvc.perform(delete(MINE + "/{id}", second).with(user(owner))).andExpect(status().isNoContent());
        mvc.perform(get(ON_TRIP, trip).with(user(owner))).andExpect(jsonPath("$.travellers", hasSize(0)));
    }

    @Test
    void membersAddTheirOwnPeopleAndTakeThemWithThem() throws Exception {
        int trip = approveTrip(owner);
        String viewer = register();
        join(viewer, trip);
        int mine = save(owner, "Ravi Rao", "1985-02-11");
        int theirs = save(viewer, "Asha Roy", "1990-02-11");
        come(owner, trip, mine).andExpect(status().isNoContent());
        come(viewer, trip, theirs).andExpect(status().isNoContent());

        String seen = body(mvc.perform(get(ON_TRIP, trip).with(user(viewer))).andExpect(status().isOk()));
        assertThat(JsonPath.<List<String>>read(seen, "$.travellers[*].name")).containsExactly("Ravi Rao", "Asha Roy");
        assertThat(JsonPath.<List<String>>read(seen, "$.travellers[*].birthDate")).containsExactly(null, "1990-02-11");
        mvc.perform(get(ON_TRIP, trip).with(user(owner)))
                .andExpect(jsonPath("$.travellers[1].birthDate").value("1990-02-11"));
        mvc.perform(delete(ON_TRIP + "/{id}", trip, mine).with(user(viewer))).andExpect(status().isNotFound());

        Long viewerId = jdbc.sql("SELECT id FROM users WHERE email = ?").param(viewer).query(Long.class).single();
        mvc.perform(delete("/api/v1/trips/{trip}/members/{user}", trip, viewerId).with(user(viewer)))
                .andExpect(status().isNoContent());
        mvc.perform(get(ON_TRIP, trip).with(user(owner))).andExpect(jsonPath("$.travellers", hasSize(1)));
    }

    @Test
    void areInTheDownloadAndGoWithTheAccount() throws Exception {
        int trip = approveTrip(owner);
        String friend = register();
        join(friend, trip);
        come(friend, trip, save(friend, "Asha Roy", "1990-02-11")).andExpect(status().isNoContent());
        // Somebody whom others still need stays without a name, but the people they saved do not.
        mvc.perform(json(post("/api/v1/trips/{trip}/expenses", trip), "{\"title\":\"Tea\",\"amount\":50}")
                .with(user(friend))).andExpect(status().is2xxSuccessful());

        mvc.perform(get("/api/v1/users/me/data").with(user(friend)))
                .andExpect(jsonPath("$.travellers[0].name").value("Asha Roy"))
                .andExpect(jsonPath("$.travellers[0].dateOfBirth").value("1990-02-11"))
                .andExpect(jsonPath("$.travellers[0].trips").isNotEmpty());
        Long friendId = jdbc.sql("SELECT id FROM users WHERE email = ?").param(friend).query(Long.class).single();
        mvc.perform(json(post("/api/v1/auth/account/delete"), "{\"password\":\"TestPassword123!\"}").with(user(friend)))
                .andExpect(status().isNoContent());
        assertThat(jdbc.sql("SELECT COUNT(*) FROM users WHERE id = ?").param(friendId).query(Integer.class).single())
                .isEqualTo(1);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM travellers WHERE user_id = ?").param(friendId)
                .query(Integer.class).single()).isZero();
        mvc.perform(get(ON_TRIP, trip).with(user(owner))).andExpect(jsonPath("$.travellers", hasSize(0)));
    }

    private void join(String email, int trip) throws Exception {
        String token = JsonPath.read(body(mvc.perform(json(post("/api/v1/trips/{trip}/invitations", trip),
                "{\"role\":\"VIEWER\"}").with(user(owner)))), "$.token");
        mvc.perform(post("/api/v1/invitations/{token}/accept", token).with(user(email)))
                .andExpect(status().is2xxSuccessful());
    }

    private ResultActions come(String email, int trip, int traveller) throws Exception {
        return mvc.perform(put(ON_TRIP + "/{id}", trip, traveller).with(user(email)));
    }

    private int save(String email, String name, String birthDate) throws Exception {
        return JsonPath.read(body(add(email, name, birthDate, true).andExpect(status().isCreated())), "$.id");
    }

    private ResultActions add(String email, String name, String birthDate, boolean allowed) throws Exception {
        return mvc.perform(json(post(MINE), """
                {"name":"%s","birthDate":"%s","gender":"FEMALE","berth":"LOWER","allowed":%b}"""
                .formatted(name, birthDate, allowed)).with(user(email)));
    }
}
