package com.trippilot.places;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.common.store.JsonCache;

import tools.jackson.core.type.TypeReference;

/** Daily forecast from Open-Meteo. Forecasts only reach about two weeks ahead. */
@Service
public class WeatherService {

    public record DailyWeather(LocalDate date, String summary, int minCelsius, int maxCelsius,
            int rainChancePercent) { }

    record Forecast(Daily daily) { }

    record Daily(List<LocalDate> time, List<Integer> weather_code, List<Double> temperature_2m_max,
            List<Double> temperature_2m_min, List<Integer> precipitation_probability_max) { }

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final int FORECAST_DAYS = 15;
    private static final Duration CACHE_TIME = Duration.ofHours(1);

    private final RestClient client;
    private final ProviderCalls calls;
    private final JsonCache cache;
    private final Clock clock;

    public WeatherService(RestClient weatherRestClient, ProviderCalls calls, JsonCache cache, Clock clock) {
        this.client = weatherRestClient;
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
