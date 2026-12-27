package com.trippilot.destination.service;

import com.trippilot.destination.dto.PlaceSearchResult;
import com.trippilot.destination.provider.GeoapifyPlacesClient;
import com.trippilot.places.Place;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.PlaceProvider;
import com.trippilot.places.Point;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PlaceSearchService {
	
    private static final int MAX_PLACES = 40;

    private final GeoapifyPlacesClient geoapifyPlacesClient;
    private final PlaceProvider places;

    public PlaceSearchService(
            GeoapifyPlacesClient geoapifyPlacesClient,
            PlaceProvider places
    ) {
        this.geoapifyPlacesClient = geoapifyPlacesClient;
        this.places = places;
    }

    public List<PlaceSearchResult> searchPlaces(String placeId) {

        if (placeId == null || placeId.isBlank()) {
            throw new IllegalArgumentException(
                    "Place ID cannot be empty."
            );
        }

        return Place.pointOf(placeId.trim()).map(this::sightsNear)
                .orElseGet(() -> geoapifyPlacesClient.searchPlaces(placeId.trim()));
    }

    private List<PlaceSearchResult> sightsNear(Point town) {
        return places.findNearby(town, PlaceKind.SIGHTS, MAX_PLACES).stream()
                .map(place -> new PlaceSearchResult(place.id(), place.name(), null, null, "India",
                        place.address(), BigDecimal.valueOf(place.latitude()), BigDecimal.valueOf(place.longitude()),
                        (int) (town.distanceTo(place.point()) * 1000), List.of("tourism.sights"), place.source(),
                        "OpenStreetMap".equals(place.source()) ? "© OpenStreetMap contributors" : null, null))
                .toList();
    }
}
