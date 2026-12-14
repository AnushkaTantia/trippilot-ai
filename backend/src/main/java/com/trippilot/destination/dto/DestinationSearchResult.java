package com.trippilot.destination.dto;

import java.math.BigDecimal;

public record DestinationSearchResult(
		String placeId,
        String name,
        String city,
        String state,
        String country,
        String formattedAddress,
        BigDecimal latitude,
        BigDecimal longitude
	) {	
}
