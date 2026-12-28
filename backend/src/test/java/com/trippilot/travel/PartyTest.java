package com.trippilot.travel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PartyTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1 |         | 1 | false",
            "2 |         | 1 | false",
            "3 |         | 2 | false",
            "3 | 1       | 1 | false",
            "3 | 9       | 1 | true",
            "4 | 4,9     | 1 | true",
            "4 | 13,15   | 2 | false",
            "4 | 13,14,16 | 2 | false",
            "6 | 6,7,8,9 | 2 | true",
            "5 | 6,7,8,9 | 2 | true"})
    void familiesShareARoom(int travelers, String ages, int rooms, boolean needsExtraBed) {
        Party party = new Party(travelers, ages == null ? List.of()
                : Stream.of(ages.split(",")).map(Integer::valueOf).toList());

        assertThat(party.rooms()).isEqualTo(rooms);
        assertThat(party.needsExtraBed()).isEqualTo(needsExtraBed);
    }
}
