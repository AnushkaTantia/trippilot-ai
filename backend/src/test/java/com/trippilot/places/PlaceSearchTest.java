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
        server.start();
        String url = "http://localhost:" + server.getAddress().getPort();
        JsonMapper json = new JsonMapper();
        JsonCache cache = new JsonCache(new MemoryStore(Clock.systemUTC()), json);
        places = new ForgivingPlaceProvider(new OpenMapPlaceProvider(
                new OpenMapProperties(true, url, url, url, "test"), new ProviderCalls(), cache),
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
