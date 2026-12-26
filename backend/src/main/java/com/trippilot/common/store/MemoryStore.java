package com.trippilot.common.store;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Used without Redis. Good enough while there is only one copy of the service. */
public class MemoryStore implements SharedStore {

    private record Entry(String value, Instant expiresAt) { }

    private static final int MAX_ENTRIES = 5_000;

    private final Clock clock;
    /** The oldest entry is dropped when the store is full. */
    private final Map<String, Entry> entries = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
            return size() > MAX_ENTRIES;
        }
    };

    public MemoryStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public synchronized Optional<String> get(String key) {
        Entry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (!clock.instant().isBefore(entry.expiresAt())) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    @Override
    public synchronized void put(String key, String value, Duration timeToLive) {
        entries.put(key, new Entry(value, clock.instant().plus(timeToLive)));
    }

    @Override
    public synchronized long increment(String key, Duration window) {
        long count = get(key).map(Long::parseLong).orElse(0L) + 1;
        Instant expiresAt = count == 1 ? clock.instant().plus(window) : entries.get(key).expiresAt();
        entries.put(key, new Entry(Long.toString(count), expiresAt));
        return count;
    }
}
