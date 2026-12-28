package com.trippilot.places;

import java.net.http.HttpClient;
import java.time.Duration;

import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.store.JsonCache;
import com.trippilot.destination.config.GeoapifyProperties;
import com.trippilot.destination.provider.GeoapifyClient;
import com.trippilot.destination.provider.GeoapifyPlacesClient;

import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableConfigurationProperties({OpenMapProperties.class, PhotoProperties.class})
class PlacesConfig {

    @Bean
    PlaceProvider placeProvider(GeoapifyProperties geoapify, GeoapifyClient locations,
            GeoapifyPlacesClient places, ProviderCalls calls, JsonMapper json,
            JsonCache cache, OpenMapProperties openMaps) {
        BuiltInPlaceProvider builtIn = new BuiltInPlaceProvider(json);
        VisitGuide guide = new VisitGuide(json);
        PlaceProvider maps;
        if (geoapify.key() != null && !geoapify.key().isBlank()) {
            maps = new GeoapifyPlaceProvider(locations, places, calls);
        } else if (openMaps.enabled()) {
            LoggerFactory.getLogger(PlacesConfig.class).info(
                    "GEOAPIFY_API_KEY is not set: using the free OpenStreetMap services for places");
            maps = new OpenMapPlaceProvider(openMaps, calls, cache);
        } else {
            return new SightInfoProvider(builtIn, guide);
        }
        return new SightInfoProvider(
                new ForgivingPlaceProvider(new CachedPlaceProvider(maps, cache), builtIn), guide);
    }

    @Bean
    RestClient weatherRestClient() {
        return openMeteo("https://api.open-meteo.com");
    }

    /** The same service keeps the weather of past years on another server. */
    @Bean
    RestClient climateRestClient() {
        return openMeteo("https://archive-api.open-meteo.com");
    }

    private static RestClient openMeteo(String url) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
}
