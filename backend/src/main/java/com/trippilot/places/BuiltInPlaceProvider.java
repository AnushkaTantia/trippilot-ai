package com.trippilot.places;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

import org.springframework.core.io.ClassPathResource;

import tools.jackson.databind.json.JsonMapper;

/**
 * Well-known cities with hand-picked sights, and other names people use for places. Works without
 * any outside service. Its hotels and restaurants are clearly named as samples.
 */
class BuiltInPlaceProvider implements PlaceProvider {

    static final String SOURCE = "TripPilot";
    private static final double MAX_DISTANCE_KM = 60;

    record City(String name, String state, double lat, double lon, List<Sight> sights) { }

    record Sight(String name, double lat, double lon, List<PlaceKind> kinds) {

        private boolean isUsuallyFree() {
            return kinds.contains(PlaceKind.BEACHES) || kinds.contains(PlaceKind.TEMPLES);
        }
    }

    record DataSet(List<City> cities, Map<String, String> aliases) { }

    private final DataSet data;

    BuiltInPlaceProvider(JsonMapper json) {
        try (InputStream stream = new ClassPathResource("demo/places.json").getInputStream()) {
            data = json.readValue(stream, DataSet.class);
        } catch (IOException e) {
            throw new IllegalStateException("Demo places could not be loaded", e);
        }
    }

    @Override
    public List<Place> findLocations(String text) {
        String wanted = usualName(text);
        return data.cities().stream().map(BuiltInPlaceProvider::location)
                .filter(place -> place.isCalled(wanted)).toList();
    }

    /** "Banaras" is Varanasi; for a whole state, a good town to start with. */
    String usualName(String text) {
        return data.aliases().getOrDefault(text.strip().toLowerCase(Locale.ROOT), text.strip());
    }

    @Override
    public List<Place> suggest(String text) {
        String start = text.strip().toLowerCase(Locale.ROOT);
        return data.cities().stream()
                .filter(city -> city.name().toLowerCase(Locale.ROOT).startsWith(start)
                        || city.name().equalsIgnoreCase(usualName(text)))
                .map(BuiltInPlaceProvider::location).toList();
    }

    private static Place location(City city) {
        String address = city.name().equals(city.state()) ? city.name() + ", India"
                : city.name() + ", " + city.state() + ", India";
        return new Place(Place.idAt(city.lat(), city.lon()), city.name(), address, city.lat(), city.lon(), SOURCE);
    }

    @Override
    public List<Place> findNearby(Point center, PlaceKind kind, int limit) {
        if (kind == PlaceKind.HOTEL || kind == PlaceKind.RESTAURANT) {
            return samples(center, kind, limit);
        }
        City city = data.cities().stream()
                .min(Comparator.comparingDouble(candidate ->
                        center.distanceTo(new Point(candidate.lat(), candidate.lon()))))
                .orElseThrow();
        if (center.distanceTo(new Point(city.lat(), city.lon())) > MAX_DISTANCE_KM) {
            return List.of();
        }
        List<Place> result = new ArrayList<>();
        for (Sight sight : city.sights()) {
            if (kind == PlaceKind.SIGHTS || sight.kinds().contains(kind)) {
                result.add(new Place("demo-" + sight.name().toLowerCase(Locale.ROOT).replace(' ', '-'),
                        sight.name(), sight.name() + ", " + city.name(), sight.lat(), sight.lon(), SOURCE,
                        sight.isUsuallyFree() ? VisitInfo.USUALLY_FREE : null));
            }
        }
        return result.stream().limit(limit).toList();
    }

    private static List<Place> samples(Point center, PlaceKind kind, int limit) {
        String label = kind == PlaceKind.HOTEL ? "Sample Hotel" : "Sample Restaurant";
        return IntStream.rangeClosed(1, Math.min(limit, 9)).mapToObj(i -> {
            double angle = i * 0.7;
            return new Place("sample-%s-%s,%s-%d".formatted(kind, center.latitude(), center.longitude(), i),
                    label + " " + i, "Near the town centre",
                    center.latitude() + 0.012 * Math.sin(angle),
                    center.longitude() + 0.012 * Math.cos(angle), SOURCE);
        }).toList();
    }
}
