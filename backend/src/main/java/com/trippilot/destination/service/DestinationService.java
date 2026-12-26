package com.trippilot.destination.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;

import com.trippilot.destination.config.GeoapifyProperties;
import com.trippilot.destination.dto.DestinationSearchResult;
import com.trippilot.destination.dto.TownSuggestion;
import com.trippilot.destination.provider.GeoapifyClient;
import com.trippilot.places.Place;
import com.trippilot.places.PlaceProvider;

@Service
public class DestinationService {
	
    private final GeoapifyClient geoapifyClient;
    private final GeoapifyProperties geoapify;
    private final PlaceProvider places;

    public DestinationService(GeoapifyClient geoapifyClient, GeoapifyProperties geoapify, PlaceProvider places) {
        this.geoapifyClient = geoapifyClient;
        this.geoapify = geoapify;
        this.places = places;
    }

    /** Towns to offer while somebody is typing. */
    public List<TownSuggestion> suggestTowns(String text) {
        return places.suggest(text.strip()).stream()
                .map(place -> new TownSuggestion(place.name(), place.address().replace(", India", ""))).toList();
    }

    public List<DestinationSearchResult> searchDestinations(String query) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException(
                    "Destination search query cannot be empty."
            );
        }

        String normalizedQuery = query.trim();

        if (geoapify.key() != null && !geoapify.key().isBlank()) {
            return geoapifyClient.searchLocations(normalizedQuery);
        }
        return places.findLocations(normalizedQuery).stream().map(DestinationService::toResult).toList();
    }

    private static DestinationSearchResult toResult(Place place) {
        String[] address = place.address().split(", ");
        return new DestinationSearchResult(place.id(), place.name(), place.name(),
                address.length > 2 ? address[1] : null, "India", place.address(),
                BigDecimal.valueOf(place.latitude()), BigDecimal.valueOf(place.longitude()));
    }
}
