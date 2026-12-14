package com.trippilot.destination.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.trippilot.destination.dto.DestinationSearchResult;
import com.trippilot.destination.provider.GeoapifyClient;

@Service
public class DestinationService {
	
	private final GeoapifyClient geoapifyClient;

    public DestinationService(GeoapifyClient geoapifyClient) {
        this.geoapifyClient = geoapifyClient;
    }

    public List<DestinationSearchResult> searchDestinations(String query) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException(
                    "Destination search query cannot be empty."
            );
        }

        String normalizedQuery = query.trim();

        return geoapifyClient.searchLocations(normalizedQuery);
    }
}
