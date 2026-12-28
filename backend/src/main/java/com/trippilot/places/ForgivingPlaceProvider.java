package com.trippilot.places;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.trippilot.common.provider.ProviderException;

/**
 * Makes sure people get an answer: well-known cities come from the built-in list, an address that
 * is too precise is shortened to its town, and planning goes on when the map service is down.
 */
class ForgivingPlaceProvider implements PlaceProvider {

    private static final Logger log = LoggerFactory.getLogger(ForgivingPlaceProvider.class);
    private static final int SUGGESTIONS = 6;

    private final PlaceProvider maps;
    private final BuiltInPlaceProvider builtIn;

    ForgivingPlaceProvider(PlaceProvider maps, BuiltInPlaceProvider builtIn) {
        this.maps = maps;
        this.builtIn = builtIn;
    }

    @Override
    public List<Place> findLocations(String text) {
        for (String attempt : attempts(builtIn.usualName(text))) {
            List<Place> found = builtIn.findLocations(attempt);
            if (found.isEmpty()) {
                found = maps.findLocations(attempt);
            }
            if (!found.isEmpty()) {
                return found;
            }
        }
        return List.of();
    }

    /** "Sector 5, Rourkela" or "my village near Rourkela": the last part is usually the town. */
    private static Set<String> attempts(String text) {
        Set<String> attempts = new LinkedHashSet<>();
        attempts.add(text.strip());
        String[] parts = text.strip().split("\\s*,\\s*");
        for (int i = 1; i < Math.min(parts.length, 3); i++) {
            attempts.add(parts[i]);
        }
        String[] words = parts[0].split("\\s+");
        if (words.length > 1) {
            attempts.add(words[words.length - 1]);
        }
        attempts.removeIf(attempt -> attempt.length() < 2 || attempt.equalsIgnoreCase("india"));
        return attempts;
    }

    @Override
    public List<Place> suggest(String text) {
        Map<String, Place> unique = new LinkedHashMap<>();
        builtIn.suggest(text).forEach(place -> unique.put(place.address(), place));
        if (unique.size() < SUGGESTIONS) {
            orNothing(() -> maps.suggest(builtIn.usualName(text))).forEach(place -> unique.putIfAbsent(place.address(), place));
        }
        return unique.values().stream().limit(SUGGESTIONS).toList();
    }

    @Override
    public List<Place> findNearby(Point center, PlaceKind kind, int limit) {
        List<Place> found = orNothing(() -> maps.findNearby(center, kind, limit));
        if (kind == PlaceKind.HOTEL || kind == PlaceKind.RESTAURANT) {
            return found.isEmpty() ? builtIn.findNearby(center, kind, limit) : found;
        }
        // The built-in sights were chosen by hand, so they come first. The map may know their opening hours.
        List<Place> sights = new ArrayList<>(builtIn.findNearby(center, kind, limit).stream()
                .map(sight -> found.stream().filter(place -> place.visit() != null && place.isSameSightAs(sight))
                        .findFirst().map(place -> sight.with(sight.visit() == null
                                ? place.visit() : place.visit().completedBy(sight.visit()))).orElse(sight)).toList());
        found.stream().filter(place -> sights.stream().noneMatch(place::isSameSightAs)).forEach(sights::add);
        return sights.stream().limit(limit).toList();
    }

    private static List<Place> orNothing(Supplier<List<Place>> search) {
        try {
            return search.get();
        } catch (ProviderException e) {
            log.warn("Map service problem, going on without it: {}", e.getMessage());
            return List.of();
        }
    }
}
