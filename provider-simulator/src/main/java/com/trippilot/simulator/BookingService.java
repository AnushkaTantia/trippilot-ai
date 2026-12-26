package com.trippilot.simulator;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class BookingService {

    record Booking(String reference, String offerId, String type, String title,
            BigDecimal amount, String currency, String status) { }

    private static final String COLUMNS =
            "SELECT reference, offer_id, type, title, amount, currency, status FROM sim_bookings ";

    private final JdbcClient jdbc;
    private final OfferRepository offers;
    private final ScenarioService scenarios;
    private final Clock clock;

    BookingService(JdbcClient jdbc, OfferRepository offers, ScenarioService scenarios, Clock clock) {
        this.jdbc = jdbc;
        this.offers = offers;
        this.scenarios = scenarios;
        this.clock = clock;
    }

    /** Repeating a request with the same key returns the first booking instead of a second one. */
    Booking book(String offerId, String idempotencyKey) {
        Optional<Booking> existing = findByKey(idempotencyKey);
        if (existing.isPresent()) {
            return sameOffer(existing.get(), offerId);
        }

        Offer offer = offers.find(offerId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found"));
        if (offer.expiresAt().isBefore(clock.instant())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Offer has expired");
        }
        if (scenarios.isEnabled(offer.type() + "_SOLD_OUT")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, offer.title() + " is sold out");
        }

        String reference = offer.type().name().charAt(0)
                + UUID.randomUUID().toString().replace("-", "").substring(0, 9).toUpperCase();
        try {
            jdbc.sql("""
                    INSERT INTO sim_bookings (reference, idempotency_key, offer_id, type, title,
                        amount, currency, status, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'CONFIRMED', ?)
                    """)
                    .params(reference, idempotencyKey, offerId, offer.type().name(), offer.title(),
                            offer.price(), offer.currency(), Timestamp.from(clock.instant()))
                    .update();
        } catch (DuplicateKeyException e) {
            // Two identical requests arrived together; the other one won.
            return sameOffer(findByKey(idempotencyKey).orElseThrow(() -> e), offerId);
        }
        return get(reference);
    }

    /** Cancelling twice is harmless, so callers can retry safely. */
    Booking cancel(String reference) {
        get(reference);
        jdbc.sql("UPDATE sim_bookings SET status = 'CANCELLED' WHERE reference = ?")
                .param(reference).update();
        return get(reference);
    }

    /**
     * For callers that never learned the reference, for example after a timeout. Nothing happens if
     * the key was never used.
     */
    void cancelByKey(String idempotencyKey) {
        jdbc.sql("UPDATE sim_bookings SET status = 'CANCELLED' WHERE idempotency_key = ?")
                .param(idempotencyKey).update();
    }

    /** Moves a cab or table to another time, free of charge. */
    Booking reschedule(String reference, LocalDateTime startsAt) {
        Booking booking = get(reference);
        if (!booking.type().equals("CAB") && !booking.type().equals("RESTAURANT")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Only cabs and tables can be moved");
        }
        jdbc.sql("UPDATE sim_bookings SET moved_to = ? WHERE reference = ?")
                .params(startsAt, reference).update();
        return get(reference);
    }

    Booking get(String reference) {
        return jdbc.sql(COLUMNS + "WHERE reference = ?").param(reference)
                .query(Booking.class).optional()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Booking not found"));
    }

    List<Booking> recent() {
        return jdbc.sql(COLUMNS + "ORDER BY created_at DESC LIMIT 50").query(Booking.class).list();
    }

    private Optional<Booking> findByKey(String key) {
        return jdbc.sql(COLUMNS + "WHERE idempotency_key = ?").param(key)
                .query(Booking.class).optional();
    }

    private Booking sameOffer(Booking booking, String offerId) {
        if (!booking.offerId().equals(offerId)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Idempotency key was already used for a different offer");
        }
        return booking;
    }
}
