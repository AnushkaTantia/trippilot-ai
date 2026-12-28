package com.trippilot.places;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class OpeningHoursTest {

    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 18);
    private static final LocalDate FRIDAY = LocalDate.of(2027, 1, 22);

    private static OpeningHours read(String text) {
        return OpeningHours.parse(text).orElseThrow();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Tu-Su 10:00-17:00 | false | true", "Sa-Th 06:00-18:30 | true | false", "We-Mo | true | true",
            "24/7 | true | true", "sunrise-sunset | true | true", "Mo-Th,Sa,Su 09:00-17:00 | true | false",
            "Tu-Su 10:00-18:00; Mo off | false | true", "Tu-Su 10:00-18:00; PH closed | false | true",
            "Mo,We-Fr 10:00-18:00; Sa, Su 10:00-19:00; Tu off; PH off | true | true",
            "Apr 01-Oct 15 08:30-17:30; Oct 16-Mar 31 09:00-17:00; Fr closed | true | false",
            "Apr-Jan 08:00-16:00 | true | true", "Jun-Oct 07:00-17:00 | false | false",
            "Oct 16-Jun 15 | true | true"})
    void knowsOnWhichDaysASightIsOpen(String hours, boolean onMonday, boolean onFriday) {
        assertThat(read(hours).isOpen(MONDAY)).isEqualTo(onMonday);
        assertThat(read(hours).isOpen(FRIDAY)).isEqualTo(onFriday);
    }

    @Test
    void knowsSeasonsThatGoOverNewYear() {
        OpeningHours hours = read("Apr-Jan 08:00-16:00");
        assertThat(hours.isOpen(LocalDate.of(2027, 1, 31))).isTrue();
        assertThat(hours.isOpen(LocalDate.of(2027, 2, 1))).isFalse();
        assertThat(hours.isOpen(LocalDate.of(2027, 3, 31))).isFalse();
        assertThat(hours.isOpen(LocalDate.of(2027, 4, 1))).isTrue();
    }

    @Test
    void knowsTheMiddayBreak() {
        assertThat(read("09:45-13:00,14:00-16:45").on(MONDAY)).extracting(OpeningHours.Period::from)
                .containsExactly(LocalTime.of(9, 45), LocalTime.of(14, 0));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Tu-Su 10:00-17:00 | Open 10:00 to 17:00, closed on Mondays",
            "Sa-Th sunrise-sunset | Open sunrise to sunset, closed on Fridays",
            "Su-Th 10:00-12:00,15:00-17:00 | Open 10:00 to 12:00 and 15:00 to 17:00, closed on Fridays and Saturdays",
            "We-Mo | Closed on Tuesdays", "24/7 | Open all day", "Oct 16-Jun 15 | Open all day"})
    void saysItInWords(String hours, String words) {
        assertThat(read(hours).describe(LocalDate.of(2027, 1, 20))).isEqualTo(words);
    }

    @Test
    void onAClosedDayItTellsTheHoursOfTheNextOpenOne() {
        // 25 January 2027 is a Monday.
        assertThat(read("Tu-Su 10:00-17:00").describe(LocalDate.of(2027, 1, 25)))
                .isEqualTo("Open 10:00 to 17:00, closed on Mondays");
        assertThat(read("May 01-Oct 31 09:00-17:00").describe(LocalDate.of(2027, 1, 25)))
                .isEqualTo("Closed at this time of the year");
    }

    /** Half-understood opening hours would send people to a closed gate. */
    @ParameterizedTest
    @ValueSource(strings = {"", "by appointment", "Mo-Su 10:00+", "week 1-20 Mo 10:00-12:00", "Mo-Su 25:00-26:00",
            "Mo-Fr 09:00-17:00 \"ask first\"", "Feb 31-Mar 02 10:00-12:00", "PH off"})
    void saysNothingInsteadOfGuessing(String hours) {
        assertThat(OpeningHours.parse(hours)).isEmpty();
    }
}
