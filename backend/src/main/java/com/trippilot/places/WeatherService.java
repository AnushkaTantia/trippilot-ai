package com.trippilot.places;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.common.store.JsonCache;

import tools.jackson.core.type.TypeReference;

/** Weather from Open-Meteo. Forecasts only reach about two weeks ahead; after that, past years tell what is usual. */
@Service
public class WeatherService {

    public record DailyWeather(LocalDate date, String summary, int minCelsius, int maxCelsius,
            int rainChancePercent) { }

    /** What the same days were like in the last years. */
    public record Climate(int minCelsius, int maxCelsius, int rainyDaysInTen, int metresHigh) {

        public List<String> tips() {
            List<String> tips = new ArrayList<>();
            if (rainyDaysInTen >= 5) {
                tips.add("It usually rains on %d of 10 days at this time of year. Take an umbrella and keep some time free."
                        .formatted(rainyDaysInTen));
            }
            if (maxCelsius >= 38) {
                tips.add("It is usually very hot at this time of year, about %d °C in the afternoon. Drink a lot, and rest at midday."
                        .formatted(maxCelsius));
            }
            if (minCelsius <= 3) {
                tips.add("Nights are usually freezing cold at this time of year, about %d °C. Pack warm clothes."
                        .formatted(minCelsius));
            }
            if (metresHigh >= 3000) {
                tips.add("This place is about %,d metres high. Rest on the first day, and ask a doctor before the trip if you have a heart or lung problem."
                        .formatted(Math.round(metresHigh / 100.0) * 100));
            }
            return tips;
        }
    }

    record Forecast(Daily daily) { }

    record History(double elevation, PastDays daily) { }

    record PastDays(List<Double> temperature_2m_max, List<Double> temperature_2m_min,
            List<Double> precipitation_sum) { }

    record Daily(List<LocalDate> time, List<Integer> weather_code, List<Double> temperature_2m_max,
            List<Double> temperature_2m_min, List<Integer> precipitation_probability_max) { }

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final int FORECAST_DAYS = 15;
    private static final Duration CACHE_TIME = Duration.ofHours(1);
    private static final Duration CLIMATE_CACHE_TIME = Duration.ofDays(30);
    private static final int PAST_YEARS = 3;
    /** The Indian weather service calls a day with this much rain a rainy day. */
    private static final double RAINY_DAY_MM = 2.5;

    private final RestClient client;
    private final RestClient history;
    private final ProviderCalls calls;
    private final JsonCache cache;
    private final Clock clock;

    public WeatherService(RestClient weatherRestClient, RestClient climateRestClient, ProviderCalls calls,
            JsonCache cache, Clock clock) {
        this.client = weatherRestClient;
        this.history = climateRestClient;
        this.calls = calls;
        this.cache = cache;
        this.clock = clock;
    }

    /** Days without a forecast are left out. A weather problem never breaks planning. */
    public Map<LocalDate, DailyWeather> forecast(Point point, LocalDate from, LocalDate to) {
        LocalDate lastForecast = LocalDate.now(clock).plusDays(FORECAST_DAYS);
        if (from.isAfter(lastForecast)) {
            return Map.of();
        }
        LocalDate end = to.isAfter(lastForecast) ? lastForecast : to;
        try {
            String key = "weather:%s,%s:%s:%s".formatted(point.latitude(), point.longitude(), from, end);
            Forecast forecast = cache.get(key, CACHE_TIME, new TypeReference<>() { },
                    () -> calls.call("Open-Meteo", () -> client.get()
                    .uri("/v1/forecast?latitude={lat}&longitude={lon}&timezone=Asia/Kolkata"
                            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,"
                            + "precipitation_probability_max&start_date={start}&end_date={end}",
                            point.latitude(), point.longitude(), from, end)
                    .retrieve().body(Forecast.class)));
            return toDays(forecast);
        } catch (ProviderException | RestClientException e) {
            log.warn("Weather is unavailable: {}", e.getClass().getSimpleName());
            return Map.of();
        }
    }

    /** Usual weather for days that no forecast reaches yet. Empty if the forecast is enough or nothing is known. */
    public Optional<Climate> climate(Point point, LocalDate from, LocalDate to) {
        if (!to.isAfter(LocalDate.now(clock).plusDays(FORECAST_DAYS))) {
            return Optional.empty();
        }
        // A few days more on both sides, so that one storm does not decide what is usual.
        List<CompletableFuture<Optional<History>>> years = IntStream.rangeClosed(1, PAST_YEARS)
                .mapToObj(ago -> CompletableFuture.supplyAsync(() -> past(point, from.minusYears(ago).minusDays(3),
                        to.minusYears(ago).plusDays(3)), Thread::startVirtualThread)).toList();
        List<History> known = years.stream().map(CompletableFuture::join).flatMap(Optional::stream).toList();
        return known.isEmpty() ? Optional.empty() : Optional.of(summary(known));
    }

    private Optional<History> past(Point point, LocalDate from, LocalDate to) {
        // The archive is some days behind.
        if (to.isAfter(LocalDate.now(clock).minusDays(7))) {
            return Optional.empty();
        }
        try {
            String key = "climate:%s,%s:%s:%s".formatted(point.latitude(), point.longitude(), from, to);
            History past = cache.get(key, CLIMATE_CACHE_TIME, new TypeReference<>() { },
                    () -> calls.call("Open-Meteo archive", () -> history.get()
                    .uri("/v1/archive?latitude={lat}&longitude={lon}&timezone=Asia/Kolkata"
                            + "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum"
                            + "&start_date={start}&end_date={end}", point.latitude(), point.longitude(), from, to)
                    .retrieve().body(History.class)));
            return Optional.ofNullable(past).filter(answer -> answer.daily() != null
                    && answer.daily().temperature_2m_max().stream().anyMatch(Objects::nonNull));
        } catch (ProviderException | RestClientException e) {
            log.warn("Past weather is unavailable: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static Climate summary(List<History> years) {
        double rainy = average(years, day -> day.precipitation_sum().stream().filter(Objects::nonNull)
                .map(millimetres -> millimetres >= RAINY_DAY_MM ? 1.0 : 0.0));
        return new Climate((int) Math.round(average(years, day -> day.temperature_2m_min().stream())),
                (int) Math.round(average(years, day -> day.temperature_2m_max().stream())),
                (int) Math.round(rainy * 10), (int) Math.round(years.getFirst().elevation()));
    }

    private static double average(List<History> years, Function<PastDays, Stream<Double>> values) {
        return years.stream().map(History::daily).flatMap(values).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).average().orElse(0);
    }

    private static Map<LocalDate, DailyWeather> toDays(Forecast forecast) {
        Map<LocalDate, DailyWeather> days = new LinkedHashMap<>();
        if (forecast == null || forecast.daily() == null) {
            return days;
        }
        Daily daily = forecast.daily();
        for (int i = 0; i < daily.time().size(); i++) {
            if (daily.temperature_2m_max().get(i) == null || daily.weather_code().get(i) == null) {
                continue;
            }
            Integer rain = daily.precipitation_probability_max().get(i);
            days.put(daily.time().get(i), new DailyWeather(daily.time().get(i),
                    describe(daily.weather_code().get(i)),
                    (int) Math.round(daily.temperature_2m_min().get(i)),
                    (int) Math.round(daily.temperature_2m_max().get(i)),
                    rain == null ? 0 : rain));
        }
        return days;
    }

    /** WMO weather codes, as documented by Open-Meteo. */
    private static String describe(int code) {
        if (code == 0) return "Clear sky";
        if (code <= 3) return "Partly cloudy";
        if (code <= 48) return "Fog";
        if (code <= 57) return "Drizzle";
        if (code <= 67) return "Rain";
        if (code <= 77) return "Snow";
        if (code <= 82) return "Rain showers";
        if (code <= 86) return "Snow showers";
        return "Thunderstorm";
    }
}
