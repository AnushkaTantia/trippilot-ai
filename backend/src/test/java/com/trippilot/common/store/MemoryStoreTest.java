package com.trippilot.common.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

class MemoryStoreTest {

    private static final Instant START = Instant.parse("2027-01-10T06:00:00Z");
    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final Clock clock = mock(Clock.class);
    private final MemoryStore store = new MemoryStore(clock);

    @BeforeEach
    void start() {
        when(clock.instant()).thenReturn(START);
    }

    @Test
    void valuesDisappearWhenTheirTimeIsOver() {
        store.put("key", "value", MINUTE);
        assertThat(store.get("key")).contains("value");

        when(clock.instant()).thenReturn(START.plusSeconds(60));
        assertThat(store.get("key")).isEmpty();
    }

    @Test
    void countingDoesNotExtendTheWindow() {
        store.increment("count", MINUTE);
        when(clock.instant()).thenReturn(START.plusSeconds(50));
        assertThat(store.increment("count", MINUTE)).isEqualTo(2);

        when(clock.instant()).thenReturn(START.plusSeconds(60));
        assertThat(store.increment("count", MINUTE)).isEqualTo(1);
    }

    @Test
    void theOldestValuesAreDroppedWhenTheStoreIsFull() {
        for (int i = 0; i <= 5_000; i++) {
            store.put("key" + i, "value", MINUTE);
        }
        assertThat(store.get("key0")).isEmpty();
        assertThat(store.get("key5000")).isPresent();
    }

    @Test
    void theCacheLoadsOnceAndDoesNotRememberFailures() {
        JsonCache cache = new JsonCache(store, JsonMapper.builder().build());
        TypeReference<List<String>> type = new TypeReference<>() { };
        AtomicInteger loads = new AtomicInteger();

        assertThatThrownBy(() -> cache.get("places", MINUTE, type, () -> {
            throw new IllegalStateException("down");
        })).hasMessage("down");
        for (int i = 0; i < 3; i++) {
            assertThat(cache.get("places", MINUTE, type, () -> {
                loads.incrementAndGet();
                return List.of("Fort Kochi");
            })).containsExactly("Fort Kochi");
        }
        assertThat(loads).hasValue(1);
    }

    @Test
    void anUnreadableCachedValueIsLoadedAgain() {
        store.put("places", "{not json", MINUTE);
        JsonCache cache = new JsonCache(store, JsonMapper.builder().build());
        assertThat(cache.get("places", MINUTE, new TypeReference<List<String>>() { }, () -> List.of("Goa")))
                .containsExactly("Goa");
    }
}
