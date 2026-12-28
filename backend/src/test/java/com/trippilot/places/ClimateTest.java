package com.trippilot.places;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpServer;
import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.store.JsonCache;
import com.trippilot.common.store.MemoryStore;
import com.trippilot.places.WeatherService.Climate;

import tools.jackson.databind.json.JsonMapper;

/** What is usual at this time of year, read from a local stand-in for the weather archive. */
class ClimateTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-01T04:00:00Z"), ZoneId.of("Asia/Kolkata"));
    private static final Point LEH = new Point(34.15, 77.58);
    private static final LocalDate JULY = LocalDate.of(2027, 7, 10);

    private final List<String> requests = new CopyOnWriteArrayList<>();
    private HttpServer server;
    private WeatherService weather;
    private int status = 200;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/v1/archive", exchange -> {
            requests.add(exchange.getRequestURI().getQuery());
            byte[] body = """
                    {"elevation":3512.0,"daily":{"time":["2026-07-10","2026-07-11","2026-07-12"],
                     "temperature_2m_max":[24.0,26.0,null],"temperature_2m_min":[2.0,4.0,null],
                     "precipitation_sum":[0.4,12.0,null]}}""".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        RestClient client = RestClient.create("http://localhost:" + server.getAddress().getPort());
        weather = new WeatherService(client, client, new ProviderCalls(),
                new JsonCache(new MemoryStore(CLOCK), new JsonMapper()), CLOCK);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void takesTheAverageOfTheLastThreeYears() {
        assertThat(weather.climate(LEH, JULY, JULY.plusDays(3))).contains(new Climate(3, 25, 5, 3512));
        assertThat(requests).hasSize(3).anyMatch(request -> request.contains("start_date=2026-07-07&end_date=2026-07-16"));

        weather.climate(LEH, JULY, JULY.plusDays(3));
        assertThat(requests).hasSize(3);
    }

    @Test
    void isNotNeededWhenThereIsAForecast() {
        assertThat(weather.climate(LEH, LocalDate.of(2027, 1, 5), LocalDate.of(2027, 1, 8))).isEmpty();
        assertThat(requests).isEmpty();
    }

    @Test
    void planningGoesOnWithoutIt() {
        status = 503;
        assertThat(weather.climate(LEH, JULY, JULY.plusDays(3))).isEmpty();
    }

    @Test
    void warnsOnlyAboutUnusualWeather() {
        assertThat(new Climate(12, 26, 1, 400).tips()).isEmpty();
        assertThat(new Climate(28, 42, 0, 200).tips()).singleElement().asString().contains("very hot", "42 °C");
        assertThat(new Climate(24, 31, 8, 10).tips()).singleElement().asString().contains("8 of 10 days");
        assertThat(new Climate(-15, -2, 1, 3512).tips()).hasSize(2)
                .anyMatch(tip -> tip.contains("-15 °C")).anyMatch(tip -> tip.contains("3,500 metres"));
    }
}
