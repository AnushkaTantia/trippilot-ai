package com.trippilot.destination.service;

import com.trippilot.destination.dto.PlaceSearchResult;
import com.trippilot.destination.provider.GeoapifyPlacesClient;
import com.trippilot.places.Photo;
import com.trippilot.places.PhotoService;
import com.trippilot.places.Place;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.PlaceProvider;
import com.trippilot.places.Point;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class PlaceSearchService {
	
    private static final int MAX_PLACES = 40;

    private final GeoapifyPlacesClient geoapifyPlacesClient;
    private final PlaceProvider places;
    private final PhotoService photos;

    public PlaceSearchService(
            GeoapifyPlacesClient geoapifyPlacesClient,
            PlaceProvider places,
            PhotoService photos
    ) {
        this.geoapifyPlacesClient = geoapifyPlacesClient;
        this.places = places;
        this.photos = photos;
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

    /** Free photos of the same places, by place ID. */
    public Map<String, Photo> findPhotos(String placeId, String town) {
        List<PhotoService.Subject> subjects = searchPlaces(placeId).stream()
                .filter(place -> place.name() != null && place.latitude() != null && place.longitude() != null)
                .map(place -> new PhotoService.Subject(place.placeId(), place.name(),
                        new Point(place.latitude().doubleValue(), place.longitude().doubleValue())))
                .toList();
        return photos.find(placeId.trim() + ":" + town.strip().toLowerCase(Locale.ROOT), town.strip(), subjects);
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
