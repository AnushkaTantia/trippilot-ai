package com.trippilot.travel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TrainRideTest {

    private static Map<String, String> train(String number, String from, String to, String departure, String arrival) {
        return Map.of("number", number, "name", "Express", "from", from, "to", to, "departure", departure,
                "arrival", arrival);
    }

    private static String describe(List<Map<String, String>> trains) {
        return TrainRide.describe(TrainRide.of(Map.of("trains", trains)));
    }

    @Test
    void saysWhereToChange() {
        Map<String, String> first = train("1", "Rourkela", "Howrah", "2027-02-10T05:50", "2027-02-10T12:30");

        assertThat(describe(List.of(first))).isEqualTo("1 Express");
        assertThat(describe(List.of(first, train("2", "Howrah", "Siliguri", "2027-02-10T14:15", "2027-02-10T23:50"))))
                .isEqualTo("1 Express, then 2 Express. Change at Howrah, with 1 h 45 min between the trains");
        assertThat(describe(List.of(first, train("2", "Sealdah", "Siliguri", "2027-02-10T19:30", "2027-02-11T05:00"))))
                .contains("Change from Howrah to Sealdah, with 7 h 0 min between");
    }

    @Test
    void otherOffersHaveNoTrains() {
        assertThat(TrainRide.of(Map.of("travelClass", "Economy"))).isEmpty();
    }

    @Test
    void pricesAreRounded() {
        assertThat(PriceRange.of(1873, 2517)).hasToString("₹1,900 to ₹2,500");
        assertThat(PriceRange.of(306, 126_740)).hasToString("₹310 to ₹1,26,500");
        assertThat(PriceRange.of(Map.of("priceLow", 0, "priceHigh", 0))).isNull();
        assertThat(PriceRange.of(Map.of())).isNull();
    }
}
