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
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;
import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.store.JsonCache;
import com.trippilot.common.store.MemoryStore;
import com.trippilot.places.PhotoService.Subject;

import tools.jackson.databind.json.JsonMapper;

/** Photos of sights, against a local stand-in for Wikipedia and Wikimedia Commons. */
class PhotoServiceTest {

    private static final Subject TEMPLE = new Subject("temple", "Jagannath Temple", new Point(19.805, 85.818));

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private String wikipedia = "{}";
    private String commons = commons("CC BY-SA 4.0", "<a href=\\\"//x\\\">Asha &amp; Ravi</a>");
    private int status = 200;
    private HttpServer server;
    private PhotoService photos;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/w/api.php", exchange -> {
            String form = URLDecoder.decode(new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8), StandardCharsets.UTF_8);
            requests.add(form);
            byte[] body = (form.contains("imageinfo") ? commons : wikipedia).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        String url = "http://localhost:" + server.getAddress().getPort();
        photos = new PhotoService(new PhotoProperties(true, url, url, "test"), new ProviderCalls(),
                new JsonCache(new MemoryStore(Clock.systemUTC()), new JsonMapper()));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static String article(String title, String file, double lat, double lon) {
        return """
                {"title":"%s","pageimage":"%s","coordinates":[{"lat":%s,"lon":%s}]}"""
                .formatted(title, file, lat, lon);
    }

    private static String pages(String more, String... pages) {
        return "{\"query\":{" + more + "\"pages\":[" + String.join(",", pages) + "]}}";
    }

    private static String commons(String license, String author) {
        return pages("", """
                {"title":"File:Big temple.jpg","imageinfo":[{"thumburl":"https://img.example/500px.jpg?utm_source=x",
                 "descriptionurl":"https://commons.example/File:Big_temple.jpg","extmetadata":{
                 "Artist":{"value":"%s"},"LicenseShortName":{"value":"%s"},
                 "LicenseUrl":{"value":"https://license.example"}}}]}""".formatted(author, license));
    }

    private Map<String, Photo> find() {
        return photos.find("puri", "Puri", List.of(TEMPLE));
    }

    @Test
    void findsThePhotoAndWhoToCredit() {
        wikipedia = pages("", article("Jagannath Temple, Puri", "Big_temple.jpg", 19.805, 85.818));
        assertThat(find()).containsEntry("temple", new Photo("https://img.example/500px.jpg",
                "https://commons.example/File:Big_temple.jpg", "Asha & Ravi", "CC BY-SA 4.0",
                "https://license.example"));
    }

    @Test
    void followsOtherNamesOfTheSamePlace() {
        wikipedia = pages("\"redirects\":[{\"from\":\"Jagannath Temple, Puri\",\"to\":\"Shri Mandir\"}],",
                article("Shri Mandir", "Big_temple.jpg", 19.806, 85.819));
        assertThat(find()).containsKey("temple");
    }

    @Test
    void looksForTheNameWithoutBrackets() {
        wikipedia = pages("", article("Jagannath Temple, Puri", "Big_temple.jpg", 19.805, 85.818));
        assertThat(photos.find("key", "Puri", List.of(new Subject("temple", "Jagannath Temple (Shri Mandir)",
                TEMPLE.point())))).containsKey("temple");
    }

    @Test
    void doesNotShowATempleWithTheSameNameSomewhereElse() {
        wikipedia = pages("", article("Jagannath Temple", "Big_temple.jpg", 12.91, 77.64));
        assertThat(find()).isEmpty();
    }

    @Test
    void doesNotShowMapsAndLogos() {
        wikipedia = pages("", article("Jagannath Temple", "Map_of_temple.svg", 19.805, 85.818));
        assertThat(find()).isEmpty();
    }

    @Test
    void doesNotShowAPhotoWithoutLicenceOrName() {
        wikipedia = pages("", article("Jagannath Temple", "Big_temple.jpg", 19.805, 85.818));
        commons = commons("", "Asha");
        assertThat(find()).isEmpty();
        commons = commons("CC BY 4.0", "");
        assertThat(photos.find("other key", "Puri", List.of(TEMPLE))).isEmpty();
    }

    @Test
    void asksOnlyOnceForTheSameTown() {
        wikipedia = pages("", article("Jagannath Temple", "Big_temple.jpg", 19.805, 85.818));
        assertThat(find()).isEqualTo(find()).hasSize(1);
        assertThat(requests).hasSize(2);
    }

    @Test
    void goesOnWithoutPhotosAndTriesAgainLater() {
        status = 503;
        assertThat(find()).isEmpty();
        status = 200;
        wikipedia = "{\"error\":{\"code\":\"maxlag\"}}";
        assertThat(find()).isEmpty();
        wikipedia = pages("", article("Jagannath Temple", "Big_temple.jpg", 19.805, 85.818));
        assertThat(find()).hasSize(1);
    }

    @Test
    void asksForAtMostFiftyTitlesAtOnce() {
        photos.find("many", "Puri", IntStream.range(0, 40)
                .mapToObj(i -> new Subject("s" + i, "Sight | " + i, TEMPLE.point())).toList());
        assertThat(requests).hasSize(2).allSatisfy(form ->
                assertThat(form.replaceAll(".*titles=([^&]*).*", "$1").split("\\|").length).isLessThanOrEqualTo(50));
    }
}
