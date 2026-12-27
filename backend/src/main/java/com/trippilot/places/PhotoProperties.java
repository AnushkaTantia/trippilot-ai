package com.trippilot.places;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Wikipedia knows the photo of a sight, Wikimedia Commons its photographer and licence. No key is needed. */
@ConfigurationProperties("trippilot.photos")
record PhotoProperties(@DefaultValue("true") boolean enabled,
        @DefaultValue("https://en.wikipedia.org") String wikipediaUrl,
        @DefaultValue("https://commons.wikimedia.org") String commonsUrl,
        @DefaultValue("trip-planner/1.0") String userAgent) { }
