package com.trippilot.places;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.trippilot.places.HotelInfo.Facility;

import tools.jackson.databind.json.JsonMapper;

class HotelInfoTest {

    private final JsonMapper json = new JsonMapper();

    private HotelInfo read(String tags) {
        return HotelInfo.of(json.readTree(tags));
    }

    @Test
    void readsWhatTheMapKnows() {
        HotelInfo hotel = read("""
                {"name":"Lake View","addr:housenumber":"12","addr:street":"MG Road","addr:city":"Kochi",
                 "addr:postcode":"682001","stars":"3","rooms":"36","check_in":"14:00","check_out":"11:00",
                 "phone":"+91 484 266 8221; +91 484 111 1111","website":"www.lakeview.example",
                 "internet_access":"wlan","air_conditioning":"yes","breakfast":"buffet","elevator":"no"}""");

        assertThat(hotel.address()).isEqualTo("12 MG Road, Kochi 682001");
        assertThat(hotel.stars()).isEqualTo(3);
        assertThat(hotel.rooms()).isEqualTo(36);
        assertThat(hotel.checkIn()).isEqualTo("14:00");
        assertThat(hotel.checkOut()).isEqualTo("11:00");
        assertThat(hotel.phone()).isEqualTo("+91 484 266 8221");
        assertThat(hotel.website()).isEqualTo("https://www.lakeview.example");
        assertThat(hotel.facilities()).containsExactly(Facility.WIFI, Facility.AIR_CONDITIONING, Facility.BREAKFAST);
        assertThat(hotel.canBeAsked()).isTrue();
        assertThat(json.readValue(json.writeValueAsString(hotel), HotelInfo.class)).isEqualTo(hotel);
    }

    @Test
    void saysNothingWhenOnlyTheNameIsKnown() {
        assertThat(read("{\"name\":\"Hotel Sea Pearl\",\"tourism\":\"hotel\",\"addr:city\":\"Puri\"}")).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "data:text/html,x", "http://", "call us", "https://localhost"})
    void leavesOutAddressesThatAreNoWebsites(String address) {
        assertThat(read("{\"website\":\"%s\"}".formatted(address))).isNull();
    }

    @ParameterizedTest
    @CsvSource({"stars, 9", "stars, luxury", "rooms, Shed", "phone, ask Ravi", "check_in, any time"})
    void leavesOutWhatMakesNoSense(String tag, String value) {
        assertThat(read("{\"%s\":\"%s\"}".formatted(tag, value))).isNull();
    }
}
