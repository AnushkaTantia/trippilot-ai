
package com.trippilot.destination.provider;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.trippilot.destination.config.GeoapifyProperties;
import com.trippilot.destination.dto.DestinationSearchResult;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GeoapifyClient {

    private final RestClient restClient;
    private final GeoapifyProperties properties;

    public GeoapifyClient(
            RestClient geoapifyRestClient,
            GeoapifyProperties properties
    ) {
        this.restClient = geoapifyRestClient;
        this.properties = properties;
    }

    public List<DestinationSearchResult> searchLocations(String query) {

        if (properties.key() == null || properties.key().isBlank()) {
            throw new GeoapifyProviderException(
                    "Geoapify API key is not configured."
            );
        }

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException(
                    "Location search query cannot be empty."
            );
        }

        try {
            Map<String, Object> response = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/geocode/search")
                            .queryParam("text", query)
                            .queryParam("limit", 5)
                            .queryParam("apiKey", properties.key())
                            .build()
                    )
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});

            if (response == null) {
                throw new GeoapifyProviderException(
                        "Geoapify returned an empty response."
                );
            }

            Object featuresObject = response.get("features");

            if (!(featuresObject instanceof List<?> features)) {
                throw new GeoapifyProviderException(
                        "Geoapify returned an unexpected response format."
                );
            }

            List<DestinationSearchResult> results = new ArrayList<>();

            for (Object featureObject : features) {

                if (!(featureObject instanceof Map<?, ?> feature)) {
                    continue;
                }

                Object propertiesObject = feature.get("properties");

                if (!(propertiesObject instanceof Map<?, ?> location)) {
                    continue;
                }

                results.add(new DestinationSearchResult(
                        getString(location, "place_id"),
                        getString(location, "name"),
                        getString(location, "city"),
                        getString(location, "state"),
                        getString(location, "country"),
                        getString(location, "formatted"),
                        getDecimal(location, "lat"),
                        getDecimal(location, "lon")
                ));
            }

            return results;

        } catch (RestClientResponseException exception) {
            throw new GeoapifyProviderException(
                    "Geoapify request failed with HTTP status "
                            + exception.getStatusCode().value(),
                    exception
            );

        } catch (ResourceAccessException exception) {
            throw new GeoapifyProviderException(
                    "Unable to connect to Geoapify. Check your network connection or try again.",
                    exception
            );
        }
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
}
