package com.trippilot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Requests per minute: login and registration per address, everything else per user, or per address
 * for visitors. Plans of visitors and messages to us are counted per hour. Many phones share one address, so the number
 * is higher than one person needs.
 */
@ConfigurationProperties("trippilot.rate-limits")
record RateLimits(@DefaultValue("10") int auth, @DefaultValue("20") int planning,
        @DefaultValue("60") int search, @DefaultValue("60") int guestPlansPerHour,
        @DefaultValue("10") int messagesPerHour) { }
