package com.trippilot.booking;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.integration.MySqlTest;

class OwnBookingIntegrationTest extends MySqlTest {

    @Autowired
    private JdbcClient jdbc;

    private String owner;
    private int trip;

    @BeforeEach
    void planATrip() throws Exception {
        owner = register();
        trip = approveTrip(owner);
    }

    @Test
    void tellsWhatToBookWhere() throws Exception {
        String list = list(owner);

        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.ahead == true)].type"))
                .containsExactly("FLIGHT", "HOTEL", "FLIGHT");
        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'FLIGHT')].sites[0].url").getFirst())
                .startsWith("https://www.google.com/travel/flights?q=").contains("2027-02-10", "2+adults");
        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'HOTEL')].sites[0].url").getFirst())
                .startsWith("https://www.booking.com/").contains("Kochi", "checkin=2027-02-10", "group_adults=2");
        assertThat(JsonPath.<List<Object>>read(list, "$.toBook[*].booking.id")).isEmpty();
    }

    @Test
    void remembersTheAgesOfTheChildren() throws Exception {
        trip = approveTrip(owner, """
                {"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10","endDate":"2027-02-15",
                 "travelers":4,"transport":"FLIGHT","needs":{"childAges":[4,9],"walking":"LITTLE","food":["JAIN"]}}""");
        String list = list(owner);

        assertThat(JsonPath.<List<Integer>>read(list, "$.toBook[0].details.childAges[*]")).containsExactly(4, 9);
        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'HOTEL')].sites[0].url").getFirst())
                .contains("group_adults=2&no_rooms=1&group_children=2&age=4&age=9");
        mvc.perform(json(post("/api/v1/planning/plans"), """
                {"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10","endDate":"2027-02-15",
                 "travelers":2,"needs":{"childAges":[19]}}""").with(user(owner))).andExpect(status().isBadRequest());
    }

    @Test
    void recordsABookingAndSharesItsCost() throws Exception {
        int flight = offer("FLIGHT");
        save(owner, flight, "{\"reference\":\" PNR123 \",\"amount\":8400.50}", 204);
        save(owner, flight, "{\"reference\":\"PNR124\",\"amount\":8500}", 204);

        String list = list(owner);
        assertThat(JsonPath.<List<String>>read(list, "$.toBook[*].booking.reference")).containsExactly("PNR124");
        mvc.perform(get("/api/v1/trips/{id}/expenses", trip).with(user(owner)))
                .andExpect(jsonPath("$.total").value(8500)).andExpect(jsonPath("$.expenses", hasSize(1)))
                .andExpect(jsonPath("$.expenses[0].fromBooking").value(true));

        Integer booking = JsonPath.<List<Integer>>read(list, "$.toBook[*].booking.id").getFirst();
        mvc.perform(delete("/api/v1/trips/{id}/own-bookings/{booking}", trip, booking).with(user(owner)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/trips/{id}/expenses", trip).with(user(owner)))
                .andExpect(jsonPath("$.expenses", hasSize(0)));
        assertThat(jdbc.sql("""
                SELECT JSON_LENGTH(payload, '$.data.departures') FROM outbox_events
                WHERE event_key = ? ORDER BY id""").param("trip-" + trip).query(Integer.class).list())
                .as("reminders").containsExactly(1, 1, 0);
    }

    @Test
    void whatDoesNotComeBackStaysACost() throws Exception {
        save(owner, offer("FLIGHT"), "{\"reference\":\"PNR123\",\"amount\":8500}", 204);
        Integer booking = JsonPath.<List<Integer>>read(list(owner), "$.toBook[*].booking.id").getFirst();
        cancel(booking, "{\"refund\":9000}").andExpect(status().isBadRequest());
        cancel(booking, "{}").andExpect(status().isBadRequest());
        cancel(booking, "{\"refund\":6000}").andExpect(status().isNoContent());
        cancel(booking, "{\"refund\":6000}").andExpect(status().isNotFound());

        assertThat(JsonPath.<List<Object>>read(list(owner), "$.toBook[*].booking.id")).as("can be booked again").isEmpty();
        mvc.perform(get("/api/v1/trips/{id}/expenses", trip).with(user(owner)))
                .andExpect(jsonPath("$.total").value(2500)).andExpect(jsonPath("$.expenses", hasSize(1)))
                .andExpect(jsonPath("$.expenses[0].fromBooking").value(false));
    }

    private ResultActions cancel(Integer booking, String refund) throws Exception {
        return mvc.perform(json(post("/api/v1/trips/{id}/own-bookings/{booking}/cancel", trip, booking), refund)
                .with(user(owner)));
    }

    @Test
    void knowsWhatCancellingATrainTicketCosts() throws Exception {
        trip = approveTrip(owner, """
                {"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10","endDate":"2027-02-20",
                 "travelers":2,"transport":"TRAIN"}""");
        save(owner, offer("TRAIN"), "{\"reference\":\"4512345678\"}", 204);
        assertThat(JsonPath.<List<Object>>read(list(owner), "$.toBook[*].cancellation.charge"))
                .as("unknown without a price").isEmpty();
        save(owner, offer("TRAIN"), "{\"reference\":\"4512345678\",\"amount\":5000}", 204);
        assertThat(JsonPath.<List<Number>>read(list(owner), "$.toBook[*].cancellation.charge")).singleElement()
                .satisfies(charge -> assertThat(charge.doubleValue()).isBetween(200.0, 600.0));
    }

    @Test
    void namesTheTrainToBook() throws Exception {
        trip = approveTrip(owner, """
                {"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10","endDate":"2027-02-20",
                 "travelers":2,"transport":"TRAIN"}""");
        String list = list(owner);

        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'TRAIN')].details.trains[0].number"))
                .containsExactly("12345", "12345");
        assertThat(JsonPath.<List<Double>>read(list, "$.toBook[?(@.type == 'TRAIN')].range.low"))
                .containsExactly(3700.0, 3700.0);
        assertThat(JsonPath.<List<Double>>read(list, "$.toBook[?(@.type == 'TRAIN')].range.high"))
                .containsExactly(6900.0, 6900.0);
        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'TRAIN')].sites[*].name"))
                .containsExactly("IRCTC", "IRCTC");
    }

    @Test
    void remembersWhetherATrainTicketIsConfirmed() throws Exception {
        trip = approveTrip(owner, """
                {"origin":"Bhubaneswar","destination":"Kochi","startDate":"2027-02-10","endDate":"2027-02-20",
                 "travelers":2,"transport":"TRAIN"}""");
        int train = offer("TRAIN");
        save(owner, train, "{\"reference\":\"4512345678\",\"ticketStatus\":\"WAITING\"}", 204);
        assertThat(JsonPath.<List<String>>read(list(owner), "$.toBook[*].booking.ticketStatus"))
                .containsExactly("WAITING");
        save(owner, train, "{\"reference\":\"4512345678\",\"ticketStatus\":\"CONFIRMED\"}", 204);
        assertThat(JsonPath.<List<String>>read(list(owner), "$.toBook[*].booking.ticketStatus"))
                .containsExactly("CONFIRMED");

        // Only trains have a waiting list like this.
        save(owner, offer("HOTEL"), "{\"ticketStatus\":\"WAITING\"}", 204);
        assertThat(JsonPath.<List<String>>read(list(owner), "$.toBook[?(@.type == 'HOTEL')].booking.ticketStatus"))
                .containsExactly((String) null);
    }

    @Test
    void knowsHowToReachTheHotel() throws Exception {
        String list = list(owner);

        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'HOTEL')].details.hotel.phone"))
                .containsExactly("+91 484 266 8221");
        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'HOTEL')].details.hotel.address"))
                .containsExactly("12 MG Road");
    }

    @Test
    void busesAreBookedOnBusSitesAndGetAReminder() throws Exception {
        trip = approveTrip(owner, """
                {"origin":"Bhubaneswar","destination":"Rayagada","startDate":"2027-02-10","endDate":"2027-02-13",
                 "travelers":2,"transport":"BUS"}""");
        String list = list(owner);

        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.ahead == true)].type"))
                .containsExactly("BUS", "HOTEL", "BUS");
        assertThat(JsonPath.<List<String>>read(list, "$.toBook[?(@.type == 'BUS')].sites[*].name"))
                .contains("redBus", "AbhiBus");
        assertThat(list).contains("\"travelClass\":\"AC seat\"");

        save(owner, offer("BUS"), "{\"reference\":\"TK42\"}", 204);
        assertThat(jdbc.sql("""
                SELECT JSON_UNQUOTE(JSON_EXTRACT(payload, '$.data.departures[0].startsAt')) FROM outbox_events
                WHERE event_key = ?""").param("trip-" + trip).query(String.class).list())
                .containsExactly("2027-02-10T09:00");
    }

    @Test
    void keepsBookingsThatAreNoLongerInThePlan() throws Exception {
        save(owner, offer("HOTEL"), "{\"reference\":\"H1\"}", 204);
        save(owner, offer("FLIGHT"), "{}", 204);
        jdbc.sql("UPDATE travel_offers SET title = 'Check in at another hotel' WHERE trip_id = ? AND type = 'HOTEL'")
                .param(trip).update();

        String list = list(owner);
        assertThat(JsonPath.<List<String>>read(list, "$.notInPlan[*].reference")).containsExactly("H1");
        assertThat(JsonPath.<List<Integer>>read(list, "$.toBook[*].booking.id")).hasSize(1);
    }

    @Test
    void onlyEditorsRecordBookings() throws Exception {
        int flight = offer("FLIGHT");
        String viewer = register();
        String invitation = JsonPath.read(body(mvc.perform(json(post("/api/v1/trips/{id}/invitations", trip),
                "{\"role\":\"VIEWER\"}").with(user(owner)))), "$.token");
        mvc.perform(post("/api/v1/invitations/{token}/accept", invitation).with(user(viewer)));

        assertThat(list(viewer)).contains("FLIGHT");
        save(viewer, flight, "{}", 404);
        save(register(), flight, "{}", 404);
        mvc.perform(get("/api/v1/trips/{id}/own-bookings", trip).with(user(register())))
                .andExpect(status().isNotFound());

        int otherTrip = approveTrip(owner);
        mvc.perform(json(put("/api/v1/trips/{id}/own-bookings/offers/{offer}", otherTrip, flight), "{}")
                .with(user(owner))).andExpect(status().isNotFound());
        save(owner, flight, "{\"amount\":-5}", 400);
    }

    private String list(String email) throws Exception {
        return body(mvc.perform(get("/api/v1/trips/{id}/own-bookings", trip).with(user(email)))
                .andExpect(status().isOk()));
    }

    private int offer(String type) throws Exception {
        return JsonPath.<List<Integer>>read(list(owner), "$.toBook[?(@.type == '" + type + "')].offerId").getFirst();
    }

    private void save(String email, int offer, String request, int expected) throws Exception {
        mvc.perform(json(put("/api/v1/trips/{id}/own-bookings/offers/{offer}", trip, offer), request)
                .with(user(email))).andExpect(status().is(expected));
    }
}
