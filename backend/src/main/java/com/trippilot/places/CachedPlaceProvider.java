package com.trippilot.places;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

import com.trippilot.common.store.JsonCache;

import tools.jackson.core.type.TypeReference;

class CachedPlaceProvider implements PlaceProvider {

    private static final Duration TIME_TO_LIVE = Duration.ofHours(24);
    private static final TypeReference<List<Place>> PLACES = new TypeReference<>() { };

    private final PlaceProvider provider;
    private final JsonCache cache;

    CachedPlaceProvider(PlaceProvider provider, JsonCache cache) {
        this.provider = provider;
        this.cache = cache;
    }

    @Override
    public List<Place> findLocations(String text) {
        return cache.get("locations:" + text.strip().toLowerCase(Locale.ROOT), TIME_TO_LIVE, PLACES,
                () -> provider.findLocations(text));
    }

    @Override
    public List<Place> suggest(String text) {
        return cache.get("suggest:" + text.strip().toLowerCase(Locale.ROOT), TIME_TO_LIVE, PLACES,
                () -> provider.suggest(text));
    }

    @Override
    public List<Place> findNearby(Point center, PlaceKind kind, int limit) {
        return cache.get("nearby:%s,%s:%s:%d".formatted(center.latitude(), center.longitude(), kind, limit),
                TIME_TO_LIVE, PLACES, () -> provider.findNearby(center, kind, limit));
    }
}
