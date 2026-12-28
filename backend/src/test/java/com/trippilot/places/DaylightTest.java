package com.trippilot.places;

import static java.time.temporal.ChronoUnit.MINUTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DaylightTest {

    /** Published times for Delhi, on the longest and on the shortest day. */
    @ParameterizedTest
    @CsvSource({"2027-06-21, 05:24, 19:22", "2027-12-21, 07:10, 17:29"})
    void followsTheSeasons(LocalDate date, LocalTime sunrise, LocalTime sunset) {
        Daylight light = Daylight.at(new Point(28.61, 77.21), date);

        assertThat(light.sunrise()).isCloseTo(sunrise, within(5, MINUTES));
        assertThat(light.sunset()).isCloseTo(sunset, within(5, MINUTES));
    }
}
