package com.trippilot.places;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.store.JsonCache;
import com.trippilot.common.store.MemoryStore;

import tools.jackson.databind.json.JsonMapper;

/** Searches as people type them, against a local stand-in for the OpenStreetMap services. */
class PlaceSearchTest {

    private static final Point ROURKELA = new Point(22.25, 84.88);

    private final Map<String, String> photon = new java.util.HashMap<>();
    private final Map<String, String> nominatim = new java.util.HashMap<>();
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private String overpass = "{\"elements\":[]}";
    private String question = "";
    private String wikidata = "{\"results\":{\"bindings\":[]}}";
    private boolean down;
    private int problem = 503;
    private HttpServer server;
    private PlaceProvider places;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/", exchange -> answer(exchange, photon, "{\"features\":[]}"));
        server.createContext("/search", exchange -> answer(exchange, nominatim, "[]"));
        server.createContext("/api/interpreter", exchange -> answer(exchange, Map.of(), overpass));
        server.createContext("/sparql", exchange -> {
            question = URLDecoder.decode(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                    StandardCharsets.UTF_8);
            answer(exchange, Map.of(), wikidata);
        });
        server.start();
        String url = "http://localhost:" + server.getAddress().getPort();
        JsonMapper json = new JsonMapper();
        JsonCache cache = new JsonCache(new MemoryStore(Clock.systemUTC()), json);
        places = new ForgivingPlaceProvider(new OpenMapPlaceProvider(
                new OpenMapProperties(true, url, url, url, url, "test"), new ProviderCalls(), cache),
                new BuiltInPlaceProvider(json));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void answer(HttpExchange exchange, Map<String, String> answers, String otherwise) throws IOException {
        String query = exchange.getRequestURI().getRawQuery();
        String text = query == null ? "" : URLDecoder.decode(
                query.replaceAll("^q=([^&]*).*", "$1"), StandardCharsets.UTF_8);
        requests.add(exchange.getRequestURI().getPath() + " " + text);
        byte[] body = answers.getOrDefault(text, otherwise).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(down ? problem : 200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private static String town(String name, String state, String type, double lat, double lon) {
        return """
                {"properties":{"name":"%s","state":"%s","countrycode":"IN","osm_value":"%s"},
                 "geometry":{"coordinates":[%s,%s]}}""".formatted(name, state, type, lon, lat);
    }

    private static String features(String... towns) {
        return "{\"features\":[" + String.join(",", towns) + "]}";
    }

    private String first(String text) {
        return places.findLocations(text).stream().findFirst().map(Place::address).orElse("nothing");
    }

    @Test
    void findsATownThatIsNotBuiltIn() {
        photon.put("Rourkela", features(town("Rourkela", "Odisha", "city", 22.25, 84.88)));
        assertThat(first("Rourkela")).isEqualTo("Rourkela, Odisha, India");
    }

    @Test
    void forgivesSpellingMistakes() {
        photon.put("Rourkella", features(town("Rourkela", "Odisha", "city", 22.25, 84.88)));
        assertThat(first("Rourkella")).startsWith("Rourkela");
    }

    @Test
    void doesNotTakeADifferentTownForASpellingMistake() {
        photon.put("Raipura", features(town("Rampur", "Uttar Pradesh", "city", 28.8, 79.0)));
        assertThat(first("Raipura")).isEqualTo("nothing");
    }

    @Test
    void understandsIndianScripts() {
        nominatim.put("राउरकेला", """
                [{"name":"Rourkela","addresstype":"city","lat":"22.25","lon":"84.88",
                  "address":{"city":"Rourkela","state":"Odisha"}}]""");
        assertThat(first("राउरकेला")).isEqualTo("Rourkela, Odisha, India");
    }

    @Test
    void aLandmarkMeansTheTownItIsIn() {
        nominatim.put("Taj Mahal", """
                [{"name":"Taj Mahal","addresstype":"tourism","lat":"27.17","lon":"78.04",
                  "address":{"city":"Agra","state":"Uttar Pradesh"}}]""");
        assertThat(first("Taj Mahal")).isEqualTo("Agra, Uttar Pradesh, India");
    }

    @Test
    void anAddressThatIsTooPreciseIsShortenedToItsTown() {
        photon.put("Rourkela", features(town("Rourkela", "Odisha", "city", 22.25, 84.88)));
        assertThat(first("Sector 99, Rourkela")).startsWith("Rourkela");
        assertThat(first("my village near Rourkela")).startsWith("Rourkela");
    }

    @Test
    void theTownComesBeforeTheDistrictWithTheSameName() {
        photon.put("sundargarh", features(town("Sundargarh", "Odisha", "county", 22.0, 84.4),
                town("Sundargarh", "Odisha", "town", 22.1, 84.0)));
        assertThat(places.findLocations("sundargarh").getFirst().latitude()).isEqualTo(22.1);
    }

    @Test
    void oldNamesAndStatesLeadToAWellKnownTown() {
        assertThat(first("Banaras")).startsWith("Varanasi");
        assertThat(first("ODISHA")).startsWith("Puri");
        assertThat(requests).isEmpty();
    }

    @Test
    void suggestionsNeverUseNominatim() {
        photon.put("rourk", features(town("Rourkela", "Odisha", "city", 22.25, 84.88)));
        assertThat(places.suggest("rourk")).extracting(Place::name).containsExactly("Rourkela");
        assertThat(places.suggest("ko")).extracting(Place::name).contains("Kochi", "Kolkata");
        assertThat(requests).noneMatch(request -> request.startsWith("/search"));
    }

    @Test
    void sortsWhatIsAroundATown() {
        overpass = """
                {"elements":[
                 {"type":"node","id":1,"lat":22.26,"lon":84.88,"tags":{"name":"Small Temple","amenity":"place_of_worship"}},
                 {"type":"way","id":2,"center":{"lat":22.27,"lon":84.9},"tags":{"name":"Hanuman Vatika",
                   "amenity":"place_of_worship","wikidata":"Q1"}},
                 {"type":"node","id":3,"lat":22.25,"lon":84.89,"tags":{"name":"Hotel One","tourism":"hotel"}},
                 {"type":"node","id":4,"lat":22.25,"lon":84.89,"tags":{"name":"Girls Hostel","tourism":"hotel"}}]}""";
        assertThat(places.findNearby(ROURKELA, PlaceKind.SIGHTS, 10)).extracting(Place::name)
                .containsExactly("Hanuman Vatika", "Small Temple");
        assertThat(places.findNearby(ROURKELA, PlaceKind.HOTEL, 10)).extracting(Place::name)
                .containsExactly("Hotel One");
    }

    @Test
    void hotelsThatPeopleCanAskComeABitEarlier() {
        String hotel = """
                {"type":"node","id":%d,"lat":%s,"lon":84.88,"tags":{"name":"%s","tourism":"hotel"%s}}""";
        String asked = hotel.formatted(2, 22.265, "Lake View", ",\"phone\":\"+91 661 250 0000\"");
        // The map service sends hotels with a phone number twice.
        overpass = "{\"elements\":[" + String.join(",", asked, hotel.formatted(1, 22.259, "Hotel One", ""), asked,
                hotel.formatted(3, 22.33, "Far Away", ",\"phone\":\"+91 661 250 0001\"")) + "]}";

        assertThat(places.findNearby(ROURKELA, PlaceKind.HOTEL, 10)).extracting(Place::name)
                .containsExactly("Lake View", "Hotel One", "Far Away");
        assertThat(places.findNearby(ROURKELA, PlaceKind.HOTEL, 10).getFirst().hotel().phone())
                .isEqualTo("+91 661 250 0000");
    }

    @Test
    void knowsWhatTheMapSaysAboutStepsAndFood() {
        overpass = "{\"elements\":[" + String.join(",", sight(1, "Museum", "\"wheelchair\":\"yes\",\"fee\":\"no\""),
                sight(2, "River Fort", "\"wheelchair\":\"no\""), sight(3, "Rose Garden", "\"wheelchair\":\"limited\""), """
                {"type":"node","id":4,"lat":22.25,"lon":84.89,"tags":{"name":"Green Leaf","amenity":"restaurant",
                 "diet:vegetarian":"only","diet:vegan":"yes","diet:halal":"no"}}""") + "]}";

        assertThat(places.findNearby(ROURKELA, PlaceKind.SIGHTS, 10)).extracting(Walk::to)
                .containsExactly(Walk.STEP_FREE, Walk.STEPS, null);
        assertThat(places.findNearby(ROURKELA, PlaceKind.RESTAURANT, 10)).singleElement()
                .extracting(Place::serves).isEqualTo(List.of(Food.VEGETARIAN, Food.VEGAN));
    }

    private static String sight(int id, String name, String tags) {
        return """
                {"type":"node","id":%d,"lat":%s,"lon":84.88,"tags":{"name":"%s","tourism":"attraction"%s}}"""
                .formatted(id, 22.25 + id * 0.003, name, tags.isEmpty() ? "" : "," + tags);
    }

    private static String languages(String id, int number) {
        return """
                {"sight":{"value":"http://www.wikidata.org/entity/%s"},"languages":{"value":"%d"}}""".formatted(id, number);
    }

    @Test
    void theMostFamousSightComesFirst() {
        overpass = "{\"elements\":[" + String.join(",", sight(1, "Rooftop view", ""), sight(5, "Cave", ""), sight(6, "Old King Statue", ""),
                sight(7, "Market Statue", "\"wikidata\":\"Q17\""), sight(8, "Giant Statue", "\"wikidata\":\"Q18\""),
                sight(2, "Small Palace", "\"wikidata\":\"Q12\""), sight(3, "Great Fort", "\"wikidata\":\"Q13\""),
                sight(4, "Grave of a king", "\"wikidata\":\"Q14\"")) + "]}";
        wikidata = "{\"results\":{\"bindings\":[" + languages("Q12", 4) + "," + languages("Q13", 60) + "," + languages("Q17", 1)
                + "," + languages("Q18", 50) + "]}}";

        assertThat(places.findNearby(ROURKELA, PlaceKind.SIGHTS, 10)).extracting(Place::name)
                .containsExactly("Great Fort", "Giant Statue", "Small Palace", "Grave of a king", "Rooftop view");
        assertThat(question).contains("wd:Q12", "wd:Q13").contains("wdt:P625");
    }

    @Test
    void placesThatNobodyWroteAboutAreLeftOutNextToTenKnownOnes() {
        List<String> sights = new java.util.ArrayList<>(List.of(sight(1, "Rooftop view", "")));
        for (int i = 2; i <= 11; i++) {
            sights.add(sight(i, "Fort number " + "ABCDEFGHIJKL".charAt(i), "\"wikidata\":\"Q1%d\"".formatted(i)));
        }
        overpass = "{\"elements\":[" + String.join(",", sights) + "]}";

        assertThat(places.findNearby(ROURKELA, PlaceKind.SIGHTS, 20)).hasSize(10)
                .extracting(Place::name).doesNotContain("Rooftop view");
    }

    @Test
    void readsFeesAndOpeningHoursFromTheMap() {
        overpass = "{\"elements\":[" + String.join(",",
                sight(1, "Museum", "\"fee\":\"yes\",\"charge\":\"15 INR\",\"opening_hours\":\"Tu-Su 10:00-17:00\""),
                sight(2, "City Park", "\"fee\":\"no\",\"opening_hours\":\"when the guard is there\""),
                sight(3, "Tower", "")) + "]}";

        assertThat(places.findNearby(ROURKELA, PlaceKind.SIGHTS, 10)).extracting(Place::visit).containsExactly(
                new VisitInfo(15, VisitInfo.Source.MAP, "Tu-Su 10:00-17:00", null, null, null, null),
                new VisitInfo(0, VisitInfo.Source.MAP, null, null, null, null, null), null);
    }

    @Test
    void planningGoesOnWhenTheMapServicesAreDown() {
        down = true;
        assertThat(places.findNearby(ROURKELA, PlaceKind.HOTEL, 5)).hasSize(5);
        assertThat(places.findNearby(ROURKELA, PlaceKind.SIGHTS, 5)).isEmpty();
        assertThat(places.suggest("ko")).isNotEmpty();
        assertThat(first("Goa")).isEqualTo("Goa, India");
    }

    @Test
    void planningGoesOnWhenTheMapServiceIsAskedTooOften() {
        down = true;
        problem = 429;
        assertThat(places.findNearby(ROURKELA, PlaceKind.HOTEL, 5)).hasSize(5);
        assertThat(requests).filteredOn(request -> request.startsWith("/api/interpreter")).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"Durgiana Temple, Shri Durgiana Mandir, true", "Tea Museum, KDHP Tea Museum, true",
            "Tomb of Itimad-ud-Daulah, I'timād-ud-Daulah's Tomb, true", "Batasia Loop, Batasia Loop and War Memorial, true",
            "Spituk Monastery, Spituk Gompa, true", "Golden Temple (Harmandir Sahib), Shri Harmandir Sahib, true",
            "Nahargarh Fort, Nahargah Fort, true", "Jaigarh Fort, Jaighar Fort, true",
            "Ram Ghat, Raj Ghat, false", "Jaigarh Fort, Nahargarh Fort, false",
            "Lotus Mahal, Khas Mahal, false", "Agra Fort, Taj Mahal, false", "Jama Masjid, Moti Masjid, false"})
    void knowsTheSameSightUnderAnotherName(String one, String other, boolean same) {
        Place first = new Place("1", one, "", 27.18, 78.02, "test");
        assertThat(first.isSameSightAs(new Place("2", other, "", 27.181, 78.02, "test"))).isEqualTo(same);
        assertThat(first.isSameSightAs(new Place("3", other, "", 27.28, 78.02, "test"))).isFalse();
        assertThat(first.isSameSightAs(new Place("4", other, "", 27.1801, 78.02, "test"))).isTrue();
    }

    /** The home page suggests these places, so a trip there always needs something to see. */
    @ParameterizedTest
    @ValueSource(strings = {"Goa", "Jaipur", "Munnar", "Varanasi", "Puri", "Udaipur", "Manali", "Agra", "Kochi",
            "Srinagar", "Rishikesh", "Darjeeling", "Amritsar", "Hampi", "Mysuru", "Leh"})
    void placesOnTheHomePageHaveSightsEvenWhenTheMapServicesAreDown(String town) {
        down = true;
        Place place = places.findLocations(town).getFirst();
        assertThat(place.name()).isEqualTo(town);
        assertThat(places.findNearby(place.point(), PlaceKind.SIGHTS, 20)).hasSizeGreaterThanOrEqualTo(6)
                .allMatch(sight -> sight.point().distanceTo(place.point()) < 60)
                .extracting(Place::id).doesNotHaveDuplicates();
    }
}
