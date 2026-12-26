package com.trippilot.places;

import java.util.List;
import java.util.Map;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.destination.provider.GeoapifyClient;
import com.trippilot.destination.provider.GeoapifyPlacesClient;

class GeoapifyPlaceProvider implements PlaceProvider {

    private static final String NAME = "Geoapify";
    private static final int RADIUS_METERS = 30_000;
    private static final Map<PlaceKind, String> CATEGORIES = Map.of(
            PlaceKind.SIGHTS, "tourism.attraction,tourism.sights",
            PlaceKind.NATURE, "natural,national_park,leisure.park",
            PlaceKind.BEACHES, "beach",
            PlaceKind.TEMPLES, "religion.place_of_worship",
            PlaceKind.HISTORY, "heritage,tourism.sights",
            PlaceKind.FUN, "entertainment",
            PlaceKind.HOTEL, "accommodation.hotel,accommodation.guest_house",
            PlaceKind.RESTAURANT, "catering.restaurant");

    private final GeoapifyClient locations;
    private final GeoapifyPlacesClient places;
    private final ProviderCalls calls;

    GeoapifyPlaceProvider(GeoapifyClient locations, GeoapifyPlacesClient places, ProviderCalls calls) {
        this.locations = locations;
        this.places = places;
        this.calls = calls;
    }

    @Override
    public List<Place> findLocations(String text) {
        return calls.call(NAME, () -> locations.searchLocations(text)).stream()
                .filter(result -> "India".equalsIgnoreCase(result.country()))
                .filter(result -> result.latitude() != null && result.longitude() != null)
                .map(result -> new Place(result.placeId(),
                        result.name() != null ? result.name()
                                : result.city() != null ? result.city() : result.formattedAddress(),
                        result.formattedAddress(), result.latitude().doubleValue(),
                        result.longitude().doubleValue(), NAME))
                .toList();
    }

    @Override
    public List<Place> findNearby(Point center, PlaceKind kind, int limit) {
        return calls.call(NAME, () -> places.searchNearby(center.latitude(), center.longitude(),
                RADIUS_METERS, CATEGORIES.get(kind), limit)).stream()
                .filter(result -> result.name() != null && !result.name().isBlank())
                .filter(result -> result.latitude() != null && result.longitude() != null)
                .map(result -> new Place(result.placeId(), result.name(), result.formattedAddress(),
                        result.latitude().doubleValue(), result.longitude().doubleValue(), NAME))
                .toList();
    }
}
