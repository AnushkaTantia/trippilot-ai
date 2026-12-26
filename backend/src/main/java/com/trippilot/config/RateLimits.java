package com.trippilot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Requests per minute: login and registration per address, everything else per user. */
@ConfigurationProperties("trippilot.rate-limits")
record RateLimits(@DefaultValue("10") int auth, @DefaultValue("20") int planning,
        @DefaultValue("60") int search) { }
