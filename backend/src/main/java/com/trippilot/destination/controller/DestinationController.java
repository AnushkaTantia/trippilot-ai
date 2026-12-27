
package com.trippilot.destination.controller;

import java.util.List;
import java.util.Map;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.destination.dto.DestinationSearchResult;
import com.trippilot.destination.dto.PhotoSearchRequest;
import com.trippilot.destination.dto.PhotoSearchRequest.Sight;
import com.trippilot.destination.dto.PlaceSearchResult;
import com.trippilot.destination.dto.TownSuggestion;
import com.trippilot.destination.service.DestinationService;
import com.trippilot.destination.service.PlaceSearchService;
import com.trippilot.places.Photo;
import com.trippilot.places.PhotoService;

@RestController
@RequestMapping("/api/v1/destinations")
@Validated
public class DestinationController {

    private final DestinationService destinationService;
    private final PlaceSearchService placeSearchService;
    private final PhotoService photos;

    public DestinationController(
            DestinationService destinationService,
            PlaceSearchService placeSearchService,
            PhotoService photos
    ) {
        this.destinationService = destinationService;
        this.placeSearchService = placeSearchService;
        this.photos = photos;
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

    /** Separate from the places and plans, so that people can read them while photos are still being found. */
    @PostMapping("/photos")
    public Map<String, Photo> findPhotos(@Valid @RequestBody PhotoSearchRequest request) {
        return photos.find(request.town().strip(), request.sights().stream().map(Sight::toSubject).toList());
    }
}
