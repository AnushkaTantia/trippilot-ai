package com.trippilot.destination.service;

import com.trippilot.destination.dto.PlaceSearchResult;
import com.trippilot.destination.provider.GeoapifyPlacesClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PlaceSearchService {
	
	private final GeoapifyPlacesClient geoapifyPlacesClient;

    public PlaceSearchService(
            GeoapifyPlacesClient geoapifyPlacesClient
    ) {
        this.geoapifyPlacesClient = geoapifyPlacesClient;
    }

    public List<PlaceSearchResult> searchPlaces(String placeId) {

        if (placeId == null || placeId.isBlank()) {
            throw new IllegalArgumentException(
                    "Place ID cannot be empty."
            );
        }

        return geoapifyPlacesClient.searchPlaces(placeId.trim());
    }
}
