package com.trippilot.trip.service;

import org.springframework.stereotype.Component;

import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.user.service.CurrentUser;

/**
 * Checks what a user may do with a trip and returns the user's id. Someone without access gets
 * "not found", so they cannot learn which trips exist.
 */
@Component
public class TripAccess {

    private final TripRepository trips;
    private final CurrentUser currentUser;

    public TripAccess(TripRepository trips, CurrentUser currentUser) {
        this.trips = trips;
        this.currentUser = currentUser;
    }

    public Long requireMember(String email, Long tripId) {
        Long userId = currentUser.require(email).getId();
        trips.findViewable(tripId, userId).orElseThrow(TripAccess::notFound);
        return userId;
    }

    public Long requireEditor(String email, Long tripId) {
        Long userId = currentUser.require(email).getId();
        trips.findEditable(tripId, userId).orElseThrow(TripAccess::notFound);
        return userId;
    }

    public Long requireOwner(String email, Long tripId) {
        Long userId = currentUser.require(email).getId();
        trips.findOwned(tripId, userId).orElseThrow(TripAccess::notFound);
        return userId;
    }

    private static TripNotFoundException notFound() {
        return new TripNotFoundException("Trip not found");
    }
}
