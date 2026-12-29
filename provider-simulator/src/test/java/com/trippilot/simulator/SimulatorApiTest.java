package com.trippilot.simulator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SimulatorApiTest {

    // Bhubaneswar to Kochi
    private static final String ROUTE =
            "?fromLat=20.29&fromLon=85.82&toLat=9.93&toLon=76.26&date=2027-02-10&travelers=2";

    @Autowired MockMvc mvc;
    @Autowired ScenarioService scenarios;

    @AfterEach
    void switchEverythingOff() {
        scenarios.all().forEach(scenario -> scenarios.set(scenario.name(), false));
    }

    @Test
    void rejectsCallsWithoutAKey() throws Exception {
        mvc.perform(get("/v1/trains" + ROUTE)).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/scenarios").header("X-Api-Key", "dev-simulator-key"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sameSearchGivesTheSamePrices() throws Exception {
        String first = search("/v1/trains" + ROUTE);
        String second = search("/v1/trains" + ROUTE);

        assertThat((Object) JsonPath.read(first, "$[*].price"))
                .isEqualTo(JsonPath.read(second, "$[*].price"));
        assertThat((String) JsonPath.read(first, "$[0].details.fromCity")).isEqualTo("Bhubaneswar");
        assertThat((String) JsonPath.read(first, "$[0].details.toCity")).isEqualTo("Ernakulam Town (Kochi)");
    }

    @Test
    void trainsAreRealAndPricesAreRanges() throws Exception {
        String result = search("/v1/trains" + ROUTE);

        assertThat((String) JsonPath.read(result, "$[0].details.trains[0].number")).isEqualTo("15906");
        assertThat((String) JsonPath.read(result, "$[0].details.trains[0].name")).contains("Vivek Express");
        assertThat((String) JsonPath.read(result, "$[0].details.trains[0].departure")).isEqualTo("2027-02-10T17:40");
        assertThat((String) JsonPath.read(result, "$[0].details.arrival"))
                .isEqualTo(JsonPath.read(result, "$[0].details.trains[0].arrival"));
        double price = JsonPath.<Number>read(result, "$[0].price").doubleValue();
        assertThat(JsonPath.<Number>read(result, "$[0].details.priceLow").doubleValue()).isLessThan(price);
        assertThat(JsonPath.<Number>read(result, "$[0].details.priceHigh").doubleValue()).isGreaterThan(price);
    }

    @Test
    void aSecondTrainLeavesAfterTheFirstArrives() throws Exception {
        // Rourkela to Darjeeling
        String result = search("/v1/trains?fromLat=22.25&fromLon=84.88&toLat=27.04&toLon=88.26&date=2027-02-10&travelers=1");

        assertThat((int) JsonPath.read(result, "$[0].details.changes")).isEqualTo(1);
        assertThat((String) JsonPath.read(result, "$[0].details.trains[1].departure"))
                .isGreaterThan(JsonPath.read(result, "$[0].details.trains[0].arrival"));
        assertThat((String) JsonPath.read(result, "$[0].details.trains[1].arrival"))
                .isEqualTo(JsonPath.read(result, "$[0].details.arrival"));
    }

    @Test
    void smallAirportsHaveNoDirectFlights() throws Exception {
        assertThat((int) JsonPath.read(search("/v1/flights" + ROUTE), "$[0].details.changes")).isEqualTo(1);
        // Delhi to Kochi
        assertThat((int) JsonPath.read(search("/v1/flights?fromLat=28.61&fromLon=77.21&toLat=9.93&toLon=76.26"
                + "&date=2027-02-10&travelers=1"), "$[0].details.changes")).isZero();
    }

    @Test
    void flightsLeaveFromTheAirportAndNotFromTheMiddleOfTheCity() {
        Hub airport = Hub.nearestAirport(12.97, 77.59);

        assertThat(airport.city()).isEqualTo("Bengaluru");
        assertThat(Hub.distanceKm(12.97, 77.59, airport.latitude(), airport.longitude())).isBetween(25.0, 33.0);
        assertThat(Hub.nearestBusStand(12.97, 77.59).latitude()).isEqualTo(12.97);
    }

    @Test
    void shortRoutesHaveNoFlights() throws Exception {
        mvc.perform(get("/v1/flights?fromLat=18.52&fromLon=73.86&toLat=19.08&toLon=72.88"
                + "&date=2027-02-10&travelers=1").header("X-Api-Key", "dev-simulator-key"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void busesGoToTownsWithoutARailway() throws Exception {
        // Kochi to Munnar
        String result = search("/v1/buses?fromLat=9.96&fromLon=76.28&toLat=10.09&toLon=77.06&date=2027-02-10&travelers=2");

        assertThat((String) JsonPath.read(result, "$[0].title")).isEqualTo("Kochi → Munnar bus");
        assertThat((int) JsonPath.read(result, "$[0].details.durationMinutes")).isBetween(200, 330);
        assertThat(JsonPath.<java.util.List<String>>read(result, "$[*].details.travelClass"))
                .contains("Ordinary seat", "AC seat").doesNotContain("AC sleeper");
    }

    @Test
    void longBusRidesAtNightHaveBeds() throws Exception {
        // Delhi to Manali
        String result = search("/v1/buses?fromLat=28.61&fromLon=77.21&toLat=32.24&toLon=77.19&date=2027-02-10&travelers=1");

        assertThat(JsonPath.<java.util.List<String>>read(result, "$[*].details.travelClass")).contains("AC sleeper");
        assertThat((int) JsonPath.read(result, "$[0].details.durationMinutes")).isBetween(660, 960);
    }

    @Test
    void noBusCrossesTheSeaOrTheWholeCountry() throws Exception {
        for (String route : new String[] {ROUTE, "?fromLat=13.08&fromLon=80.27&toLat=11.62&toLon=92.73&date=2027-02-10&travelers=2",
                "?fromLat=9.96&fromLon=76.28&toLat=10.57&toLon=72.64&date=2027-02-10&travelers=2"}) {
            mvc.perform(get("/v1/buses" + route).header("X-Api-Key", "dev-simulator-key"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        }
    }

    @Test
    void repeatedBookingRequestDoesNotBookTwice() throws Exception {
        String offer = firstTrain();
        String first = body(book(offer, "key-1").andExpect(status().isCreated()));
        String second = body(book(offer, "key-1").andExpect(status().isCreated()));

        assertThat((String) JsonPath.read(first, "$.reference"))
                .isEqualTo(JsonPath.read(second, "$.reference"));
    }

    @Test
    void sameKeyForAnotherOfferIsRejected() throws Exception {
        book(firstTrain(), "key-2").andExpect(status().isCreated());
        book(firstTrain(), "key-2").andExpect(status().is(422));
    }

    @Test
    void cancellingTwiceIsSafe() throws Exception {
        String reference = JsonPath.read(body(book(firstTrain(), "key-3")), "$.reference");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/v1/bookings/" + reference + "/cancel")
                    .header("X-Api-Key", "dev-simulator-key"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        }
    }

    @Test
    void cancelsByKeyWhenTheReferenceWasNeverReceived() throws Exception {
        String reference = JsonPath.read(body(book(firstTrain(), "key-5")), "$.reference");
        for (String key : new String[] {"key-5", "never-used"}) {
            mvc.perform(post("/v1/bookings/cancel-by-key").header("X-Api-Key", "dev-simulator-key")
                    .header("Idempotency-Key", key)).andExpect(status().isNoContent());
        }
        mvc.perform(get("/v1/bookings/" + reference).header("X-Api-Key", "dev-simulator-key"))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void cabsCanBeMovedButTrainsCannot() throws Exception {
        String cab = JsonPath.read(body(mvc.perform(post("/v1/cabs/search")
                .header("X-Api-Key", "dev-simulator-key").contentType(MediaType.APPLICATION_JSON)
                .content("{\"distanceKm\":12,\"passengers\":2,\"pickup\":\"2027-02-10T09:00:00\"}"))),
                "$[0].id");
        move(JsonPath.read(body(book(cab, "key-6")), "$.reference")).andExpect(status().isOk());
        move(JsonPath.read(body(book(firstTrain(), "key-7")), "$.reference")).andExpect(status().is(422));
    }

    private ResultActions move(String reference) throws Exception {
        return mvc.perform(post("/v1/bookings/" + reference + "/reschedule")
                .header("X-Api-Key", "dev-simulator-key").contentType(MediaType.APPLICATION_JSON)
                .content("{\"startsAt\":\"2027-02-10T11:00:00\"}"));
    }

    @Test
    void controlPanelCanSellOutTrainsAndTakeProvidersDown() throws Exception {
        String offer = firstTrain();
        enable("TRAIN_SOLD_OUT");
        book(offer, "key-4").andExpect(status().isConflict());

        enable("PROVIDER_DOWN");
        mvc.perform(get("/v1/trains" + ROUTE).header("X-Api-Key", "dev-simulator-key"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void hotelPriceCoversRoomsAndNights() throws Exception {
        String result = body(mvc.perform(post("/v1/hotels/search")
                .header("X-Api-Key", "dev-simulator-key").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"hotels":[{"id":"h1","name":"Lake View"}],"checkIn":"2027-02-10",
                         "checkOut":"2027-02-13","travelers":3}""")).andExpect(status().isOk()));

        double perNight = ((Number) JsonPath.read(result, "$[0].details.pricePerRoomPerNight")).doubleValue();
        double total = ((Number) JsonPath.read(result, "$[0].price")).doubleValue();
        assertThat(total).isEqualTo(perNight * 3 * 2);

        String oneRoom = body(mvc.perform(post("/v1/hotels/search")
                .header("X-Api-Key", "dev-simulator-key").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"hotels":[{"id":"h1","name":"Lake View"}],"checkIn":"2027-02-10",
                         "checkOut":"2027-02-13","travelers":3,"rooms":1}""")).andExpect(status().isOk()));
        assertThat(((Number) JsonPath.read(oneRoom, "$[0].price")).doubleValue()).isEqualTo(perNight * 3);
    }

    @Test
    void childrenPayLess() throws Exception {
        String family = ROUTE.replace("travelers=2", "travelers=5") + "&childAges=1,4,9";
        double train = price("/v1/trains" + ROUTE) / 2;
        double flight = price("/v1/flights" + ROUTE) / 2;

        assertThat(price("/v1/trains" + family)).isEqualTo(train * 3);
        assertThat(price("/v1/flights" + family)).isEqualTo(flight * 4 + 3000);
        mvc.perform(get("/v1/trains" + ROUTE + "&childAges=40").header("X-Api-Key", "dev-simulator-key"))
                .andExpect(status().isBadRequest());
    }

    private double price(String path) throws Exception {
        return ((Number) JsonPath.read(search(path), "$[0].price")).doubleValue();
    }

    private void enable(String scenario) throws Exception {
        mvc.perform(put("/admin/scenarios/" + scenario).header("X-Admin-Key", "dev-admin-key")
                .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(status().isOk());
    }

    private String firstTrain() throws Exception {
        return JsonPath.read(search("/v1/trains" + ROUTE), "$[0].id");
    }

    private String search(String url) throws Exception {
        return body(mvc.perform(get(url).header("X-Api-Key", "dev-simulator-key"))
                .andExpect(status().isOk()));
    }

    private ResultActions book(String offerId, String key) throws Exception {
        return mvc.perform(post("/v1/bookings").header("X-Api-Key", "dev-simulator-key")
                .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
                .content("{\"offerId\":\"" + offerId + "\"}"));
    }

    private String body(ResultActions actions) throws Exception {
        return actions.andReturn().getResponse().getContentAsString();
    }
}
