package com.trippilot.travel;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TaxesTest {

    @ParameterizedTest
    @CsvSource({
            "FLIGHT, Economy, 50.00",
            "TRAIN, AC 3 Tier (3A), 50.00",
            "TRAIN, Sleeper (SL), 0",
            "BUS, AC sleeper, 50.00",
            "BUS, Ordinary seat, 0"})
    void dependOnTheClass(OfferType type, String travelClass, BigDecimal taxes) {
        assertThat(Taxes.inside(type, Map.of("travelClass", travelClass), BigDecimal.valueOf(1050)))
                .isEqualByComparingTo(taxes);
    }

    @Test
    void areHigherInExpensiveRooms() {
        Map<String, Object> stay = Map.of("nights", 2, "rooms", 2);
        assertThat(Taxes.inside(OfferType.HOTEL, stay, BigDecimal.valueOf(4 * 7875)))
                .as("7,500 for a night, and 5%").isEqualByComparingTo("1500");
        assertThat(Taxes.inside(OfferType.HOTEL, stay, BigDecimal.valueOf(4 * 11_800)))
                .as("10,000 for a night, and 18%").isEqualByComparingTo("7200");
    }

    @Test
    void areNotInEntryFeesOrFreeThings() {
        assertThat(Taxes.inside(null, Map.of(), BigDecimal.TEN)).isZero();
        assertThat(Taxes.inside(OfferType.RESTAURANT, Map.of(), BigDecimal.ZERO)).isZero();
        assertThat(Taxes.inside(OfferType.CAB, Map.of(), null)).isZero();
    }
}
