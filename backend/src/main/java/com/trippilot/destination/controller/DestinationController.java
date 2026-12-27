
package com.trippilot.destination.controller;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.destination.dto.DestinationSearchResult;
import com.trippilot.destination.dto.PlaceSearchResult;
import com.trippilot.destination.dto.TownSuggestion;
import com.trippilot.destination.service.DestinationService;
import com.trippilot.destination.service.PlaceSearchService;
import com.trippilot.places.Photo;

@RestController
@RequestMapping("/api/v1/destinations")
@Validated
public class DestinationController {

    private final DestinationService destinationService;
    private final PlaceSearchService placeSearchService;

    public DestinationController(
            DestinationService destinationService,
            PlaceSearchService placeSearchService
    ) {
        this.destinationService = destinationService;
        this.placeSearchService = placeSearchService;
    }

    @GetMapping("/search")
    public List<DestinationSearchResult> searchDestinations(
            @RequestParam
            @NotBlank(message = "Search query cannot be blank.")
            @Size(
                    min = 2,
                    max = 120,
                    message = "Search query must contain between 2 and 120 characters."
            )
            String query
    ) {
        return destinationService.searchDestinations(query);
    }

    @GetMapping("/towns")
    public List<TownSuggestion> suggestTowns(@RequestParam @Size(min = 2, max = 120) String text) {
        return destinationService.suggestTowns(text);
    }

    @GetMapping("/places")
    public List<PlaceSearchResult> searchPlaces(
            @RequestParam
            @NotBlank(message = "Place ID cannot be blank.")
            @Size(
                    max = 256,
                    message = "Place ID cannot exceed 256 characters."
            )
            String placeId
    ) {
        return placeSearchService.searchPlaces(placeId);
    }

    /** Separate from the places, so that people can read the list while photos are still being found. */
    @GetMapping("/photos")
    public Map<String, Photo> findPhotos(@RequestParam @NotBlank @Size(max = 256) String placeId,
            @RequestParam @NotBlank @Size(max = 120) String town) {
        return placeSearchService.findPhotos(placeId, town);
    }
}
