package com.trippilot.travel;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** A priced option from a travel provider, valid until it expires. */
public record Offer(String id, OfferType type, String provider, String title, BigDecimal price,
        String currency, Instant expiresAt, Map<String, Object> details) {

    public String text(String key) {
        Object value = details.get(key);
        return value == null ? null : value.toString();
    }

    public double number(String key) {
        return details.get(key) instanceof Number number ? number.doubleValue() : 0;
    }

    public LocalDateTime time(String key) {
        return LocalDateTime.parse(text(key));
    }

    /** Null if this is the exact price. */
    public PriceRange range() {
        return PriceRange.of(details);
    }

    public List<TrainRide> trains() {
        return TrainRide.of(details);
    }
}
