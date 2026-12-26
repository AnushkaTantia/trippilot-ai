package com.trippilot.simulator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/** A priced option that can be booked until it expires. */
public record Offer(
        String id,
        OfferType type,
        String provider,
        String title,
        BigDecimal price,
        String currency,
        Instant expiresAt,
        Map<String, Object> details) {
}
