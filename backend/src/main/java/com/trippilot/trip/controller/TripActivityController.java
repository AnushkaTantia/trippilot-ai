
package com.trippilot.trip.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

import com.trippilot.trip.dto.AddTripActivitiesRequest;
import com.trippilot.trip.dto.TripActivityResponse;
import com.trippilot.trip.service.TripActivityService;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/activities")
public class TripActivityController {

    private final TripActivityService tripActivityService;

    public TripActivityController(
            TripActivityService tripActivityService) {
        this.tripActivityService = tripActivityService;
    }

    @PostMapping
    public ResponseEntity<List<TripActivityResponse>> addActivities(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long tripId,
            @Valid @RequestBody AddTripActivitiesRequest request) {

        String authenticatedEmail = jwt.getSubject();

        List<TripActivityResponse> activities =
                tripActivityService.addActivities(
                        authenticatedEmail,
                        tripId,
                        request);

        return ResponseEntity.ok(activities);
    }

    @GetMapping
    public ResponseEntity<List<TripActivityResponse>> getActivities(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long tripId) {

        String authenticatedEmail = jwt.getSubject();

        List<TripActivityResponse> activities =
                tripActivityService.getActivities(
                        authenticatedEmail,
                        tripId);

        return ResponseEntity.ok(activities);
    }

    @DeleteMapping("/{activityId}")
    public ResponseEntity<Void> deleteActivity(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long tripId,
            @PathVariable Long activityId) {

        String authenticatedEmail = jwt.getSubject();

        tripActivityService.deleteActivity(
                authenticatedEmail,
                tripId,
                activityId);

        return ResponseEntity.noContent().build();
    }
}
