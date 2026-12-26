package com.trippilot.places;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.common.store.JsonCache;
import com.trippilot.destination.config.GeoapifyProperties;

import tools.jackson.core.type.TypeReference;

/** Road distance and driving time. Falls back to an estimate, which is marked as one. */
@Service
public class RouteService {

    public record Route(double distanceKm, int minutes, boolean estimated) { }

    private static final Logger log = LoggerFactory.getLogger(RouteService.class);
    private static final Duration CACHE_TIME = Duration.ofHours(24);
    private static final double ROAD_DETOUR_FACTOR = 1.3;

    private final RestClient client;
    private final GeoapifyProperties geoapify;
    private final ProviderCalls calls;
    private final JsonCache cache;

    public RouteService(RestClient geoapifyRestClient, GeoapifyProperties geoapify, ProviderCalls calls,
            JsonCache cache) {
        this.client = geoapifyRestClient;
        this.geoapify = geoapify;
        this.calls = calls;
        this.cache = cache;
    }

    public Route drive(Point from, Point to) {
        if (geoapify.key() == null || geoapify.key().isBlank() || from.distanceTo(to) < 0.3) {
            return estimate(from, to);
        }
        String waypoints = "%s,%s|%s,%s".formatted(from.latitude(), from.longitude(),
                to.latitude(), to.longitude());
        try {
            Route route = cache.get("route:" + waypoints, CACHE_TIME, new TypeReference<>() { },
                    () -> read(calls.call("Geoapify routing", () -> client.get()
                            .uri("/v1/routing?waypoints={waypoints}&mode=drive&apiKey={key}",
                                    waypoints, geoapify.key())
                            .retrieve().body(new ParameterizedTypeReference<Map<String, Object>>() { }))));
            return route != null ? route : estimate(from, to);
        } catch (ProviderException | RestClientException e) {
            log.warn("Routing failed, using an estimate: {}", e.getClass().getSimpleName());
            return estimate(from, to);
        }
    }

    /** Null when no road connects the two places. */
    private static Route read(Map<String, Object> body) {
        if (body != null && body.get("features") instanceof List<?> features && !features.isEmpty()
                && features.get(0) instanceof Map<?, ?> feature
                && feature.get("properties") instanceof Map<?, ?> properties
                && properties.get("distance") instanceof Number meters
                && properties.get("time") instanceof Number seconds) {
            return new Route(meters.doubleValue() / 1000, (int) Math.ceil(seconds.doubleValue() / 60), false);
        }
        return null;
    }

    /** City traffic is slow; long distances use highways. */
    public static Route estimate(Point from, Point to) {
        double km = Math.max(0.5, from.distanceTo(to) * ROAD_DETOUR_FACTOR);
        double speed = km < 40 ? 25 : km < 150 ? 40 : 50;
        return new Route(km, (int) Math.ceil(km / speed * 60) + 5, true);
    }
}
