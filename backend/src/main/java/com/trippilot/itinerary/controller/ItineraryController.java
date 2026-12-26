package com.trippilot.itinerary.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.itinerary.dto.CreateItineraryWithDaysRequest;
import com.trippilot.itinerary.dto.ItineraryResponse;
import com.trippilot.itinerary.service.ItineraryService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/itinerary")
class ItineraryController {

    private final ItineraryService itineraries;

    ItineraryController(ItineraryService itineraries) {
        this.itineraries = itineraries;
    }

    /** 204 when the trip has no itinerary yet. */
    @GetMapping
    ResponseEntity<ItineraryResponse> latest(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return itineraries.findLatest(jwt.getSubject(), tripId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ItineraryResponse create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @Valid @RequestBody CreateItineraryWithDaysRequest request) {
        return itineraries.createItinerary(jwt.getSubject(), tripId, request);
    }
}
