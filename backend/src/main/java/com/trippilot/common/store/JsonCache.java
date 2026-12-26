package com.trippilot.common.store;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Remembers answers from other companies' services, which are slow and often limited per day. */
@Component
public class JsonCache {

    private final SharedStore store;
    private final JsonMapper json;

    public JsonCache(SharedStore store, JsonMapper json) {
        this.store = store;
        this.json = json;
    }

    /** Only answers are remembered. If loading fails, the next call tries again. */
    public <T> T get(String key, Duration timeToLive, TypeReference<T> type, Supplier<T> load) {
        Optional<T> cached = store.get(key).flatMap(text -> read(text, type));
        if (cached.isPresent()) {
            return cached.get();
        }
        T value = load.get();
        if (value != null) {
            store.put(key, json.writeValueAsString(value), timeToLive);
        }
        return value;
    }

    /** A new version of this service may not understand what an older one has stored. */
    private <T> Optional<T> read(String text, TypeReference<T> type) {
        try {
            return Optional.ofNullable(json.readValue(text, type));
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }
}
