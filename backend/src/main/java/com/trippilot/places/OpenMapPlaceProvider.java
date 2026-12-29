package com.trippilot.places;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.common.store.JsonCache;
import com.trippilot.places.VisitInfo.Source;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;

/**
 * Finds any town or village in India, and what is around it, in OpenStreetMap. Photon forgives
 * spelling mistakes, Nominatim knows other names and Indian scripts, Overpass lists sights, and Wikidata
 * knows which of them are famous.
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
    private static final Pattern MINOR = Pattern.compile(
            "(?i)(cave|stream|statue|view|view ?point|sunset point|sunrise point|ruins|fort|temple|garden|park)|.* statue");
    private static final int MINOR_FAME = 3;
    private static final double UNKNOWN_HOTEL_KM = 1.5;
    private static final MediaType SPARQL_RESULT = MediaType.parseMediaType("application/sparql-results+json");
    private static final Pattern RUPEES = Pattern.compile("(?:₹|Rs\\.?|INR)?\\s*(\\d{1,5})\\s*(?:₹|Rs\\.?|INR)?");
    private static final Logger log = LoggerFactory.getLogger(OpenMapPlaceProvider.class);

    private record Found(Place place, String type) { }

    /** @param wikidataId null for places that nobody has written about */
    private record Sight(Place place, Set<PlaceKind> kinds, String wikidataId, int names) { }

    private final RestClient photon;
    private final RestClient nominatim;
    private final RestClient overpass;
    private final RestClient wikidata;
    private final ProviderCalls calls;
    private final JsonCache cache;

    OpenMapPlaceProvider(OpenMapProperties settings, ProviderCalls calls, JsonCache cache) {
        this.photon = client(settings.photonUrl(), settings, 5);
        this.nominatim = client(settings.nominatimUrl(), settings, 5);
        this.overpass = client(settings.overpassUrl(), settings, 15);
        this.wikidata = client(settings.wikidataUrl(), settings, 6);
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
                nwr{area}[amenity=place_of_worship][name][wikidata];)->.all;
                nwr.all[wikidata];out tags center 400;
                nwr.all[!wikidata];out tags center 200;
                nwr{area}[leisure=park][name];out tags center 60;
                nwr{area}[amenity=place_of_worship][name];out tags center 60;
                nwr{area}[tourism~"^(hotel|guest_house|resort)$"][name]->.hotels;
                nwr.hotels[~"^(phone|contact:phone|website|contact:website)$"~"."];out tags center 80;
                nwr.hotels;out tags center 80;
                nwr{area}[amenity=restaurant][name];out tags center 80;
                """.replace("{area}", area);
    }

    private Map<PlaceKind, List<Place>> sort(Point center, JsonNode body) {
        // A busy server answers with "200 OK" and a remark instead of the data.
        if (body.path("elements").isEmpty() && body.has("remark")) {
            return null;
        }
        List<Sight> sights = new ArrayList<>();
        for (JsonNode element : body.path("elements")) {
            read(element, sights);
        }
        Map<String, Integer> fame = fame(sights);
        // "Cave" or "Some General Statue" helps nobody, unless it is really known.
        sights.removeIf(sight -> MINOR.matcher(sight.place().name()).matches()
                && fameOf(sight, fame) <= MINOR_FAME);
        Map<PlaceKind, List<Place>> result = new EnumMap<>(PlaceKind.class);
        for (PlaceKind kind : PlaceKind.values()) {
            boolean nearestFirst = kind == PlaceKind.HOTEL || kind == PlaceKind.RESTAURANT;
            Comparator<Sight> nearest = Comparator.comparingDouble(
                    sight -> center.distanceTo(sight.place().point()) + unknownHotel(sight.place()));
            result.put(kind, new ArrayList<>(sights.stream().filter(sight -> sight.kinds().contains(kind))
                    .sorted(nearestFirst ? nearest
                            : Comparator.<Sight>comparingInt(sight -> fameOf(sight, fame)).reversed()
                                    .thenComparing(nearest))
                    .map(Sight::place).distinct().toList()));
        }
        // Next to famous sights, nobody needs a gate or a staircase that only the map knows.
        Set<Place> known = sights.stream().filter(sight -> sight.wikidataId() != null).map(Sight::place)
                .collect(Collectors.toSet());
        if (result.get(PlaceKind.SIGHTS).stream().filter(known::contains).count() >= ENOUGH_SIGHTS * 2) {
            result.get(PlaceKind.SIGHTS).retainAll(known);
        }
        // In a small town, the park and the temple are the sights.
        List<Place> all = result.get(PlaceKind.SIGHTS);
        if (all.size() < ENOUGH_SIGHTS * 2) {
            Stream.of(PlaceKind.TEMPLES, PlaceKind.NATURE).flatMap(kind -> result.get(kind).stream())
                    .filter(place -> !all.contains(place)).limit(ENOUGH_SIGHTS * 2L).forEach(all::add);
        }
        return result;
    }

    /** People can ask a hotel with a phone number or a website before they book, so it comes a bit earlier. */
    private static double unknownHotel(Place place) {
        return place.hotel() != null && place.hotel().canBeAsked() ? 0 : UNKNOWN_HOTEL_KM;
    }

    /** In how many languages Wikipedia has an article about a sight. Without an answer, planning goes on. */
    private Map<String, Integer> fame(List<Sight> sights) {
        String ids = sights.stream().map(Sight::wikidataId).filter(Objects::nonNull).distinct()
                .map(id -> "wd:" + id).collect(Collectors.joining(" "));
        if (ids.isEmpty()) {
            return Map.of();
        }
        // The map sometimes links a grave to the person, or a statue to the article about statues. That is not
        // the fame of the sight. Only real places have a location (P625).
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("query", """
                SELECT ?sight ?languages WHERE { VALUES ?sight { %s } ?sight wikibase:sitelinks ?languages.
                FILTER EXISTS { ?sight wdt:P625 ?location } }""".formatted(ids));
        try {
            JsonNode body = calls.call("Wikidata", () -> wikidata.post().uri("/sparql")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).accept(SPARQL_RESULT)
                    .body(form).retrieve().body(JsonNode.class));
            Map<String, Integer> fame = new HashMap<>();
            for (JsonNode row : body.path("results").path("bindings")) {
                String address = row.path("sight").path("value").asString("");
                fame.put(address.substring(address.lastIndexOf('/') + 1),
                        Integer.parseInt(row.path("languages").path("value").asString("0")));
            }
            return fame;
        } catch (ProviderException | RestClientException e) {
            log.warn("Wikidata problem, sorting the sights without it: {}", e.getMessage());
            return Map.of();
        }
    }

    private static int fameOf(Sight sight, Map<String, Integer> fame) {
        if (sight.wikidataId() == null) {
            return sight.names();
        }
        return fame.isEmpty() ? sight.names() + 10
                : Math.max(fame.getOrDefault(sight.wikidataId(), 0), sight.names()) + 1;
    }

    private static void read(JsonNode element, List<Sight> sights) {
        JsonNode tags = element.path("tags");
        JsonNode position = element.has("center") ? element.path("center") : element;
        String name = tags.path("name:en").asString(tags.path("name").asString("")).strip();
        Set<PlaceKind> kinds = kinds(tags, name.toLowerCase(Locale.ROOT));
        if (name.isBlank() || kinds.isEmpty() || !position.has("lat")) {
            return;
        }
        int names = (int) tags.propertyNames().stream().filter(tag -> tag.startsWith("name:")).count();
        String wikidataId = tags.path("wikidata").asString("").split(";")[0].strip();
        String id = "osm-" + element.path("type").asString("").charAt(0) + element.path("id").asLong();
        String town = tags.path("addr:city").asString("");
        sights.add(new Sight(new Place(id, name, town.isBlank() ? name : name + ", " + town,
                position.path("lat").asDouble(), position.path("lon").asDouble(), SOURCE, visit(tags), serves(tags),
                kinds.contains(PlaceKind.HOTEL) ? HotelInfo.of(tags) : null), kinds,
                wikidataId.matches("Q\\d+") ? wikidataId : null, names));
    }

    private static List<Food> serves(JsonNode tags) {
        List<Food> served = Stream.of(Food.values()).filter(food -> Set.of("yes", "only").contains(
                tags.path("diet:" + food.name().toLowerCase(Locale.ROOT)).asString(""))).toList();
        return served.isEmpty() ? null : served;
    }

    private static Walk walk(JsonNode tags) {
        return switch (tags.path("wheelchair").asString("")) {
            case "yes", "designated" -> Walk.STEP_FREE;
            case "no" -> Walk.STEPS;
            default -> null;
        };
    }

    private static VisitInfo visit(JsonNode tags) {
        VisitInfo info = fees(tags);
        Walk walk = walk(tags);
        return walk == null ? info : info == null
                ? new VisitInfo(null, Source.MAP, null, null, null, null, null, walk, null) : info.with(walk);
    }

    private static VisitInfo fees(JsonNode tags) {
        String hours = OpeningHours.parse(tags.path("opening_hours").asString(""))
                .map(known -> tags.path("opening_hours").asString()).orElse(null);
        Matcher charge = RUPEES.matcher(tags.path("charge").asString(""));
        if (charge.matches()) {
            return new VisitInfo(Integer.valueOf(charge.group(1)), Source.MAP, hours, null, null, null, null);
        }
        if (tags.path("fee").asString("").equals("no")) {
            return new VisitInfo(0, Source.MAP, hours, null, null, null, null);
        }
        boolean isUsuallyFree = !tags.path("fee").asString("").equals("yes")
                && (tags.path("amenity").asString("").equals("place_of_worship")
                || Set.of("beach", "waterfall").contains(tags.path("natural").asString(""))
                || tags.path("tourism").asString("").equals("viewpoint"));
        if (isUsuallyFree) {
            return new VisitInfo(0, Source.USUAL, hours, null, null, null, null);
        }
        return hours == null ? null : new VisitInfo(null, Source.MAP, hours, null, null, null, null);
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
