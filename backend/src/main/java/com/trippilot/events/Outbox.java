package com.trippilot.events;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/**
 * Transactional outbox. An event is stored in the same transaction as the change it describes, so
 * there is never an event without a change, or a change without its event.
 */
@Component
public class Outbox {

    public static final String BOOKING_TOPIC = "booking.events";
    public static final String TRIP_TOPIC = "trip.events";
    /** Emails about somebody's account. They can hold codes and links, so nothing keeps them for long. */
    public static final String ACCOUNT_TOPIC = "account.events";

    public record Recipient(String email, String name) { }

    public record TripEvent(String eventId, String type, Instant occurredAt, Long tripId, String tripTitle,
            List<Recipient> recipients, Map<String, Object> data) { }

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    public Outbox(JdbcClient jdbc, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    /** Tells every member of the trip. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(String topic, String type, Long tripId, Map<String, Object> data) {
        String title = jdbc.sql("SELECT title FROM trips WHERE id = ?").param(tripId).query(String.class).single();
        List<Recipient> members = jdbc.sql("""
                SELECT u.email, COALESCE(p.first_name, 'traveller') AS name
                FROM trip_members m JOIN users u ON u.id = m.user_id
                LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE m.trip_id = ?
                """).param(tripId).query(Recipient.class).list();
        TripEvent event = new TripEvent(UUID.randomUUID().toString(), type, clock.instant(), tripId, title,
                members, data);
        // Events of one trip share a key, so Kafka keeps them in order.
        store(topic, "trip-" + tripId, event);
    }

    /** Tells one person something about their account. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void addForPerson(String type, String email, Map<String, Object> data) {
        store(ACCOUNT_TOPIC, "account-" + Integer.toHexString(email.hashCode()),
                new TripEvent(UUID.randomUUID().toString(), type, clock.instant(), null, null,
                        List.of(new Recipient(email, "traveller")), data));
    }

    private void store(String topic, String key, TripEvent event) {
        jdbc.sql("INSERT INTO outbox_events (event_id, topic, event_key, payload) VALUES (?, ?, ?, ?)")
                .params(event.eventId(), topic, key, json.writeValueAsString(event)).update();
    }
}
