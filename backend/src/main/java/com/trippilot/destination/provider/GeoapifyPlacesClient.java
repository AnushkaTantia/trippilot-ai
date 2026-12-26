package com.trippilot.destination.provider;

import com.trippilot.destination.config.GeoapifyProperties;
import com.trippilot.destination.dto.PlaceSearchResult;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class GeoapifyPlacesClient {
	
	private static final String CATEGORY = "tourism.attraction";
    private static final int RESULT_LIMIT = 20;

    private final RestClient restClient;
    private final GeoapifyProperties properties;

    public GeoapifyPlacesClient(
            RestClient geoapifyRestClient,
            GeoapifyProperties properties
    ) {
        this.restClient = geoapifyRestClient;
        this.properties = properties;
    }

    public List<PlaceSearchResult> searchPlaces(String placeId) {

        if (placeId == null || placeId.isBlank()) {
            throw new IllegalArgumentException(
                    "Place ID cannot be empty."
            );
        }
        return search(CATEGORY, "place:" + placeId, RESULT_LIMIT);
    }

    /** Finds places of the given categories around a point. */
    public List<PlaceSearchResult> searchNearby(
            double latitude, double longitude, int radiusMeters, String categories, int limit) {

        return search(categories,
                "circle:%s,%s,%d".formatted(longitude, latitude, radiusMeters), limit);
    }

    private List<PlaceSearchResult> search(String categories, String filter, int limit) {

        if (properties.key() == null || properties.key().isBlank()) {
            throw new GeoapifyProviderException(
                    "Geoapify API key is not configured."
            );
        }

        try {
            Map<String, Object> response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v2/places")
                            .queryParam("categories", categories)
                            .queryParam("filter", filter)
                            .queryParam("limit", limit)
                            .queryParam("apiKey", properties.key())
                            .build()
                    )
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});

            if (response == null) {
                throw new GeoapifyProviderException(
                        "Geoapify returned an empty Places response."
                );
            }

            Object featuresObject = response.get("features");

            if (!(featuresObject instanceof List<?> features)) {
                throw new GeoapifyProviderException(
                        "Geoapify returned an unexpected Places response format."
                );
            }

            List<PlaceSearchResult> results = new ArrayList<>();

            for (Object featureObject : features) {

                if (!(featureObject instanceof Map<?, ?> feature)) {
                    continue;
                }

                Object propertiesObject = feature.get("properties");

                if (!(propertiesObject instanceof Map<?, ?> place)) {
                    continue;
                }

                Map<?, ?> datasource = getMap(place, "datasource");

                results.add(new PlaceSearchResult(
                        getString(place, "place_id"),
                        getString(place, "name"),
                        getString(place, "city"),
                        getString(place, "state"),
                        getString(place, "country"),
                        getString(place, "formatted"),
                        getDecimal(place, "lat"),
                        getDecimal(place, "lon"),
                        getInteger(place, "distance"),
                        getStringList(place, "categories"),
                        getString(datasource, "sourcename"),
                        getString(datasource, "attribution"),
                        getString(datasource, "license")
                ));
            }

            return results;

        } catch (RestClientResponseException exception) {
            throw new GeoapifyProviderException(
                    "Geoapify Places request failed with HTTP status "
                            + exception.getStatusCode().value(),
                    exception
            );

        } catch (ResourceAccessException exception) {
            throw new GeoapifyProviderException(
                    "Unable to connect to Geoapify Places API. "
                            + "Check your network connection or try again.",
                    exception
            );
        }
    }

    private Map<?, ?> getMap(Map<?, ?> data, String key) {
        Object value = data.get(key);
        return value instanceof Map<?, ?> map ? map : Map.of();
    }

    private String getString(Map<?, ?> data, String key) {
        Object value = data.get(key);
        return value == null ? null : value.toString();
    }

    private BigDecimal getDecimal(Map<?, ?> data, String key) {
        Object value = data.get(key);

        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }

        return null;
    }

    private Integer getInteger(Map<?, ?> data, String key) {
        Object value = data.get(key);

        if (value instanceof Number number) {
            return number.intValue();
        }

        return null;
    }

    private List<String> getStringList(Map<?, ?> data, String key) {
        Object value = data.get(key);

        if (!(value instanceof List<?> items)) {
            return List.of();
        }

        return items.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .toList();
    }
}
