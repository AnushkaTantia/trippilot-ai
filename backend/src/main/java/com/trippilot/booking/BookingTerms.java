package com.trippilot.booking;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.trippilot.booking.CancellationRules.Quote;
import com.trippilot.booking.CancellationRules.Ticket;
import com.trippilot.travel.Taxes;
import com.trippilot.travel.TravelOfferRepository;

import tools.jackson.databind.json.JsonMapper;

/** Taxes and cancellation charges of what was booked in demo booking. */
@Component
class BookingTerms {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final TravelOfferRepository offers;
    private final JsonMapper json;
    private final Clock clock;

    BookingTerms(TravelOfferRepository offers, JsonMapper json, Clock clock) {
        this.offers = offers;
        this.json = json;
        this.clock = clock;
    }

    /** If it is cancelled now. */
    Quote cancelling(Checkout checkout, Booking booking) {
        Map<?, ?> details = details(booking);
        LocalDateTime now = LocalDateTime.now(clock.withZone(INDIA));
        LocalDateTime bought = checkout.getCreatedAt().atOffset(ZoneOffset.UTC).atZoneSameInstant(INDIA)
                .toLocalDateTime();
        return CancellationRules.demo(new Ticket(booking.getType(),
                details.get("travelClass") instanceof String text ? text : null, 1, count(details, "travelers"),
                count(details, "nights"), booking.getPrice(),
                booking.getStartsAt() == null ? now : booking.getStartsAt(), bought, null), now);
    }

    BigDecimal taxes(Booking booking) {
        return Taxes.inside(booking.getType(), details(booking), booking.getPrice());
    }

    private Map<?, ?> details(Booking booking) {
        return booking.getTravelOfferId() == null ? Map.of() : offers.findById(booking.getTravelOfferId())
                .<Map<?, ?>>map(offer -> json.readValue(offer.getDetails(), Map.class)).orElse(Map.of());
    }

    private static int count(Map<?, ?> details, String key) {
        return details.get(key) instanceof Number number ? Math.max(1, number.intValue()) : 1;
    }
}
