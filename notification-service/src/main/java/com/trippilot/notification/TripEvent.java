package com.trippilot.notification;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Something that happened to a trip, as published by core-service. */
record TripEvent(String eventId, String type, Instant occurredAt, Long tripId, String tripTitle,
        List<Recipient> recipients, Map<String, Object> data) {

    record Recipient(String email, String name) { }

    String text(String key) {
        return data == null || data.get(key) == null ? "" : data.get(key).toString();
    }
}
