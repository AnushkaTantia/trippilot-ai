package com.trippilot.destination.dto;

import java.math.BigDecimal;
import java.util.List;

public record PlaceSearchResult(
		String placeId,
        String name,
        String city,
        String state,
        String country,
        String formattedAddress,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer distanceMeters,
        List<String> categories,
        String sourceName,
        String attribution,
        String license
	) {

}
