package com.trippilot.common.store;

import java.time.Duration;
import java.util.Optional;

/** Small, short-lived values shared by all copies of this service. Losing them is never a problem. */
public interface SharedStore {

    Optional<String> get(String key);

    void put(String key, String value, Duration timeToLive);

    /** Adds one and returns the new value. The count starts again once the window has passed. */
    long increment(String key, Duration window);
}
