package com.trippilot.booking;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.trippilot.booking.CancellationRules.Quote;
import com.trippilot.booking.CancellationRules.Ticket;
import com.trippilot.booking.OwnBookingService.TicketStatus;
import com.trippilot.travel.OfferType;

class CancellationRulesTest {

    private static final LocalDateTime START = LocalDateTime.of(2027, 2, 10, 18, 0);

    /** Two people, 4,000 rupees */
    @ParameterizedTest
    @CsvSource({
            "AC 3 Tier (3A), 100, 378", "AC 3 Tier (3A), 72, 1000", "AC 3 Tier (3A), 25, 1000",
            "AC 3 Tier (3A), 24, 2000", "AC 3 Tier (3A), 9, 2000", "AC 3 Tier (3A), 8, 4000",
            "AC 3 Tier (3A), -1, 4000",
            "Sleeper (SL), 100, 240", "AC First Class (1A), 100, 504"})
    void trainsFollowTheRulesOfTheRailway(String travelClass, int hoursBefore, int charge) {
        Quote quote = CancellationRules.train(train(travelClass, 4000, null), START.minusHours(hoursBefore));
        assertThat(quote.charge()).isEqualByComparingTo(BigDecimal.valueOf(charge));
        assertThat(quote.refund()).isEqualByComparingTo(BigDecimal.valueOf(4000 - charge));
    }

    @Test
    void theChargeIsNeverLessThanTheFixedOneNorMoreThanThePrice() {
        assertThat(CancellationRules.train(train("Sleeper (SL)", 600, null), START.minusHours(30)).charge())
                .isEqualByComparingTo("240");
        assertThat(CancellationRules.train(train("Sleeper (SL)", 200, null), START.minusHours(100)).refund()).isZero();
    }

    @Test
    void tellsUntilWhenItStaysLikeThis() {
        assertThat(CancellationRules.train(train("Sleeper (SL)", 4000, null), START.minusHours(100)).until())
                .isEqualTo(START.minusHours(72));
        assertThat(CancellationRules.train(train("Sleeper (SL)", 4000, null), START.minusHours(2)).until()).isNull();
    }

    @Test
    void ticketsWithoutAPlaceCostLittleUntilHalfAnHourBefore() {
        Ticket waiting = train("Sleeper (SL)", 4000, TicketStatus.WAITING);
        assertThat(CancellationRules.train(waiting, START.minusHours(2)).charge()).isEqualByComparingTo("120");
        assertThat(CancellationRules.train(waiting, START.minusMinutes(29)).refund()).isZero();
        assertThat(CancellationRules.train(train("AC 3 Tier (3A)", 4000, TicketStatus.RAC), START.minusHours(2)).charge())
                .isEqualByComparingTo("126");
    }

    /** Booked 10 days before the flight */
    @ParameterizedTest
    @CsvSource({"239, 0", "193, 0", "191, 4000", "25, 4000", "24, 10000"})
    void flightsAreFreeForTwoDaysAfterBooking(int hoursBefore, int charge) {
        Ticket flight = ticket(OfferType.FLIGHT, 1, 10_000, START.minusDays(10));
        assertThat(CancellationRules.demo(flight, START.minusHours(hoursBefore)).charge())
                .isEqualByComparingTo(BigDecimal.valueOf(charge));
    }

    @Test
    void aFlightInLessThanAWeekIsNotFree() {
        Ticket flight = ticket(OfferType.FLIGHT, 1, 10_000, START.minusDays(5));
        assertThat(CancellationRules.demo(flight, START.minusDays(5).plusHours(1)).charge()).isEqualByComparingTo("4000");
    }

    @ParameterizedTest
    @CsvSource({
            "HOTEL, 49, 0", "HOTEL, 47, 3000", "HOTEL, -1, 9000",
            "BUS, 25, 900", "BUS, 7, 4500", "BUS, 5, 9000",
            "CAB, 5, 0", "CAB, 3, 4500", "CAB, -1, 9000",
            "RESTAURANT, -1, 0"})
    void theOthersHaveTheRulesOfTheDemo(OfferType type, int hoursBefore, int charge) {
        assertThat(CancellationRules.demo(ticket(type, 3, 9000, null), START.minusHours(hoursBefore)).charge())
                .isEqualByComparingTo(BigDecimal.valueOf(charge));
    }

    private static Ticket train(String travelClass, int price, TicketStatus status) {
        return new Ticket(OfferType.TRAIN, travelClass, 1, 2, 0, BigDecimal.valueOf(price), START, null, status);
    }

    private static Ticket ticket(OfferType type, int nights, int price, LocalDateTime boughtAt) {
        return new Ticket(type, null, 1, 2, nights, BigDecimal.valueOf(price), START, boughtAt, null);
    }
}
