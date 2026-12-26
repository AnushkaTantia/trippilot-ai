package com.trippilot.places;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.store.JsonCache;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

/**
 * Finds any town or village in India, and what is around it, in OpenStreetMap. Photon forgives
 * spelling mistakes, Nominatim knows other names and Indian scripts, Overpass lists sights.
 */
class OpenMapPlaceProvider implements PlaceProvider {

    private static final String SOURCE = "OpenStreetMap";
    private static final Duration CACHE_TIME = Duration.ofDays(1);
    private static final TypeReference<Map<PlaceKind, List<Place>>> AROUND = new TypeReference<>() { };
    /** Biggest first: "Sundargarh" is the town rather than the district around it. */
    private static final List<String> SIZES = List.of("city", "town", "municipality", "village", "suburb",
            "county", "state_district", "hamlet");
    private static final int NEAR_KM = 40;
    private static final int FAR_KM = 90;
    private static final int ENOUGH_SIGHTS = 5;

    private record Found(Place place, String type) { }

    private record Sight(Place place, Set<PlaceKind> kinds, int fame) { }

    private final RestClient photon;
    private final RestClient nominatim;
    private final RestClient overpass;
    private final ProviderCalls calls;
    private final JsonCache cache;

    OpenMapPlaceProvider(OpenMapProperties settings, ProviderCalls calls, JsonCache cache) {
        this.photon = client(settings.photonUrl(), settings, 5);
        this.nominatim = client(settings.nominatimUrl(), settings, 5);
        this.overpass = client(settings.overpassUrl(), settings, 15);
        this.calls = calls;
        this.cache = cache;
    }

    private static RestClient client(String url, OpenMapProperties settings, int seconds) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build());
        factory.setReadTimeout(Duration.ofSeconds(seconds));
        return RestClient.builder().baseUrl(url).requestFactory(factory)
                .defaultHeader(HttpHeaders.USER_AGENT, settings.userAgent()).build();
    }

    /** Only Photon: Nominatim does not allow a request for every letter typed. */
    @Override
    public List<Place> suggest(String text) {
        // Somebody typing "sundar" is more likely to mean a town than a hamlet.
        return photon(text).stream().sorted(Comparator.comparingInt(found -> SIZES.indexOf(found.type())))
                .map(Found::place).limit(6).toList();
    }

    @Override
    public List<Place> findLocations(String text) {
        List<Place> similar = photon(text).stream().map(Found::place).toList();
        List<Place> exact = similar.stream().filter(place -> place.isCalled(text)).toList();
        if (!exact.isEmpty()) {
            return exact;
        }
        // Perhaps an older name, another script or a landmark.
        List<Found> others = nominatim(text);
        List<Place> towns = others.stream().filter(found -> SIZES.contains(found.type()))
                .map(Found::place).toList();
        List<Place> misspelt = similar.stream().filter(place -> looksLike(place.name(), text)).toList();
        return Stream.of(towns, misspelt, others.stream().map(Found::place).toList())
                .filter(list -> !list.isEmpty()).findFirst().orElse(List.of());
    }

    /** One wrong letter in four is a spelling mistake; more is a different place. */
    private static boolean looksLike(String name, String text) {
        String a = name.toLowerCase(Locale.ROOT);
        String b = text.split(",")[0].strip().toLowerCase(Locale.ROOT);
        int[] row = IntStream.rangeClosed(0, b.length()).toArray();
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int above = row[j];
                int change = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                row[j] = Math.min(diagonal + change, Math.min(above, row[j - 1]) + 1);
                diagonal = above;
            }
        }
        return row[b.length()] <= Math.max(1, b.length() / 4);
    }

    private List<Found> photon(String text) {
        JsonNode body = calls.call("Photon", () -> photon.get()
                .uri("/api/?q={text}&limit=30&lang=en&osm_tag=place&bbox=68,6,97.5,37", text)
                .retrieve().body(JsonNode.class));
        List<Found> results = new ArrayList<>();
        for (JsonNode feature : body.path("features")) {
            JsonNode about = feature.path("properties");
            String type = about.path("osm_value").asString("");
            if (about.path("countrycode").asString("").equals("IN") && SIZES.contains(type)) {
                JsonNode position = feature.path("geometry").path("coordinates");
                results.add(new Found(location(about.path("name").asString(""), about.path("state").asString(""),
                        position.path(1).asDouble(), position.path(0).asDouble()), type));
            }
        }
        // Keeps Photon's order, except that a bigger place with exactly this name comes first.
        results.sort(Comparator.comparingInt(found ->
                found.place().isCalled(text) ? SIZES.indexOf(found.type()) : SIZES.size()));
        return results;
    }

    private List<Found> nominatim(String text) {
        JsonNode body = calls.call("Nominatim", () -> nominatim.get()
                .uri("/search?q={text}&countrycodes=in&format=jsonv2&addressdetails=1&accept-language=en&limit=5",
                        text)
                .retrieve().body(JsonNode.class));
        List<Found> results = new ArrayList<>();
        for (JsonNode found : body) {
            JsonNode address = found.path("address");
            String type = found.path("addresstype").asString("");
            // For a landmark, the town it is in: "Taj Mahal" is a trip to Agra.
            String name = SIZES.contains(type) ? found.path("name").asString("")
                    : Stream.of("city", "town", "municipality", "village", "county", "state_district")
                            .map(part -> address.path(part).asString("")).filter(part -> !part.isBlank())
                            .findFirst().orElse("");
            if (!name.isBlank()) {
                results.add(new Found(location(name, address.path("state").asString(""),
                        Double.parseDouble(found.path("lat").asString()),
                        Double.parseDouble(found.path("lon").asString())),
                        type));
            }
        }
        return results;
    }

    private static Place location(String name, String state, double latitude, double longitude) {
        String address = state.isBlank() || state.equals(name) ? name + ", India" : name + ", " + state + ", India";
        return new Place(Place.idAt(latitude, longitude), name, address, latitude, longitude, SOURCE);
    }

    @Override
    public List<Place> findNearby(Point center, PlaceKind kind, int limit) {
        Map<PlaceKind, List<Place>> around = around(center, NEAR_KM);
        boolean tooFew = kind == PlaceKind.HOTEL ? around.get(kind).isEmpty()
                : kind == PlaceKind.SIGHTS && around.get(kind).size() < ENOUGH_SIGHTS;
        if (tooFew) {
            around = around(center, FAR_KM);
        }
        return around.getOrDefault(kind, List.of()).stream().limit(limit).toList();
    }

    /** Everything is read with one request, because this service is slow and shared by many. */
    private Map<PlaceKind, List<Place>> around(Point center, int kilometres) {
        String key = "around:%s,%s:%d".formatted(center.latitude(), center.longitude(), kilometres);
        return cache.get(key, CACHE_TIME, AROUND, () -> sort(center, calls.call("Overpass", () -> {
            LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("data", query(center, kilometres));
            return overpass.post().uri("/api/interpreter").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(JsonNode.class);
        })));
    }

    private static String query(Point center, int kilometres) {
        String area = "(around:%d,%s,%s)".formatted(kilometres * 1000, center.latitude(), center.longitude());
        return """
                [out:json][timeout:14];
                (nwr{area}[tourism~"^(attraction|viewpoint|museum|zoo|theme_park)$"][name];
                nwr{area}[historic~"^(fort|monument|castle|palace|ruins|archaeological_site)$"][name];
                nwr{area}[natural~"^(beach|waterfall)$"][name];
                nwr{area}[waterway~"^(waterfall|dam)$"][name];
                nwr{area}[leisure~"^(nature_reserve|water_park)$"][name];
                nwr{area}[amenity=place_of_worship][name][wikidata];);out tags center 500;
                nwr{area}[leisure=park][name];out tags center 60;
                nwr{area}[amenity=place_of_worship][name];out tags center 60;
                nwr{area}[tourism~"^(hotel|guest_house|resort)$"][name];out tags center 80;
                nwr{area}[amenity=restaurant][name];out tags center 80;
                """.replace("{area}", area);
    }

    private static Map<PlaceKind, List<Place>> sort(Point center, JsonNode body) {
        // A busy server answers with "200 OK" and a remark instead of the data.
        if (body.path("elements").isEmpty() && body.has("remark")) {
            return null;
        }
        List<Sight> sights = new ArrayList<>();
        for (JsonNode element : body.path("elements")) {
            read(element, sights);
        }
        Map<PlaceKind, List<Place>> result = new EnumMap<>(PlaceKind.class);
        for (PlaceKind kind : PlaceKind.values()) {
            boolean nearestFirst = kind == PlaceKind.HOTEL || kind == PlaceKind.RESTAURANT;
            Comparator<Sight> nearest = Comparator.comparingDouble(
                    sight -> center.distanceTo(sight.place().point()));
            result.put(kind, new ArrayList<>(sights.stream().filter(sight -> sight.kinds().contains(kind))
                    .sorted(nearestFirst ? nearest
                            : Comparator.comparingInt(Sight::fame).reversed().thenComparing(nearest))
                    .map(Sight::place).distinct().toList()));
        }
        // In a small town, the park and the temple are the sights.
        List<Place> all = result.get(PlaceKind.SIGHTS);
        if (all.size() < ENOUGH_SIGHTS * 2) {
            Stream.of(PlaceKind.TEMPLES, PlaceKind.NATURE).flatMap(kind -> result.get(kind).stream())
                    .filter(place -> !all.contains(place)).limit(ENOUGH_SIGHTS * 2L).forEach(all::add);
        }
        return result;
    }

    private static void read(JsonNode element, List<Sight> sights) {
        JsonNode tags = element.path("tags");
        JsonNode position = element.has("center") ? element.path("center") : element;
        String name = tags.path("name:en").asString(tags.path("name").asString("")).strip();
        Set<PlaceKind> kinds = kinds(tags, name.toLowerCase(Locale.ROOT));
        if (name.isBlank() || kinds.isEmpty() || !position.has("lat")) {
            return;
        }
        // Places that people have described in many languages are worth a visit.
        int fame = (int) tags.propertyNames().stream().filter(tag -> tag.startsWith("name:")).count()
                + (tags.has("wikidata") || tags.has("wikipedia") ? 10 : 0)
                + (tags.path("tourism").asString("").equals("attraction") ? 3 : 0);
        String id = "osm-" + element.path("type").asString("").charAt(0) + element.path("id").asLong();
        String town = tags.path("addr:city").asString("");
        sights.add(new Sight(new Place(id, name, town.isBlank() ? name : name + ", " + town,
                position.path("lat").asDouble(), position.path("lon").asDouble(), SOURCE), kinds, fame));
    }

    private static Set<PlaceKind> kinds(JsonNode tags, String name) {
        String tourism = tags.path("tourism").asString("");
        String leisure = tags.path("leisure").asString("");
        String amenity = tags.path("amenity").asString("");
        Set<PlaceKind> kinds = EnumSet.noneOf(PlaceKind.class);
        if (Set.of("hotel", "guest_house", "resort").contains(tourism)) {
            // Student hostels are often marked as hotels.
            return name.contains("hostel") ? kinds : EnumSet.of(PlaceKind.HOTEL);
        }
        if (amenity.equals("restaurant")) {
            return EnumSet.of(PlaceKind.RESTAURANT);
        }
        if (Set.of("attraction", "viewpoint", "museum", "zoo", "theme_park").contains(tourism)) {
            kinds.add(PlaceKind.SIGHTS);
        }
        if (tags.has("historic") || tourism.equals("museum")) {
            kinds.addAll(Set.of(PlaceKind.HISTORY, PlaceKind.SIGHTS));
        }
        if (tags.path("natural").asString("").equals("beach")) {
            kinds.addAll(Set.of(PlaceKind.BEACHES, PlaceKind.SIGHTS));
        }
        if (tags.has("waterway") || tags.path("natural").asString("").equals("waterfall")
                || leisure.equals("nature_reserve") || tourism.equals("viewpoint")) {
            kinds.addAll(Set.of(PlaceKind.NATURE, PlaceKind.SIGHTS));
        }
        if (leisure.equals("park") && !name.contains("gym")) {
            kinds.add(PlaceKind.NATURE);
        }
        if (leisure.equals("water_park") || Set.of("zoo", "theme_park").contains(tourism)) {
            kinds.addAll(Set.of(PlaceKind.FUN, PlaceKind.SIGHTS));
        }
        if (amenity.equals("place_of_worship")) {
            kinds.add(PlaceKind.TEMPLES);
            if (tags.has("wikidata")) {
                kinds.add(PlaceKind.SIGHTS);
            }
        }
        return kinds;
    }
}
