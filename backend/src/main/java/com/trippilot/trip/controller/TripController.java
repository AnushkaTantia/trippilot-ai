package com.trippilot.trip.controller;

import org.springframework.http.HttpStatus;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.security.oauth2.jwt.Jwt;

import jakarta.validation.Valid;

import com.trippilot.trip.dto.CreateTripRequest;
import com.trippilot.trip.dto.TripResponse;
import com.trippilot.trip.service.TripService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;

@RestController
@RequestMapping("/api/v1/trips")
public class TripController {
	
	private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping
    public ResponseEntity<TripResponse> createTrip(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateTripRequest request) {

        String authenticatedEmail = jwt.getSubject();

        TripResponse response = tripService.createTrip(
                authenticatedEmail,
                request
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
    
    @GetMapping
    public ResponseEntity<List<TripResponse>> getMyTrips(
            @AuthenticationPrincipal Jwt jwt) {

        String authenticatedEmail = jwt.getSubject();

        List<TripResponse> trips = tripService.getMyTrips(authenticatedEmail);

        return ResponseEntity.ok(trips);
    }
    
    @GetMapping("/{tripId}")
    public ResponseEntity<TripResponse> getTripById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long tripId) {

        String authenticatedEmail = jwt.getSubject();

        TripResponse trip = tripService.getTripById(authenticatedEmail, tripId);

        return ResponseEntity.ok(trip);
    }
    
    @PutMapping("/{tripId}")
    public ResponseEntity<TripResponse> updateTrip(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long tripId,
            @Valid @RequestBody CreateTripRequest request) {

        String authenticatedEmail = jwt.getSubject();

        TripResponse updatedTrip = tripService.updateTrip(
                authenticatedEmail, tripId, request
        );

        return ResponseEntity.ok(updatedTrip);
    }
    
    @DeleteMapping("/{tripId}")
    public ResponseEntity<Void> deleteTrip(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long tripId) {

        String authenticatedEmail = jwt.getSubject();

        tripService.deleteTrip(authenticatedEmail, tripId);

        return ResponseEntity.noContent().build();
    }

}
