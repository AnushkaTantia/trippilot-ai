package com.trippilot.trip.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.events.Outbox;
import com.trippilot.trip.dto.CreateTripRequest;
import com.trippilot.trip.dto.TripResponse;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.entity.TripMember;
import com.trippilot.trip.entity.TripRole;
import com.trippilot.trip.repository.TripMemberRepository;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserRepository;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Map;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;

@Service
public class TripService {
	
    private static final String DEFAULT_CURRENCY = "INR";

	private final TripRepository tripRepository;
    private final UserRepository userRepository;
    private final TripMemberRepository tripMemberRepository;
    private final JsonMapper objectMapper;
    private final Outbox outbox;

    public TripService(
            TripRepository tripRepository,
            UserRepository userRepository,
            TripMemberRepository tripMemberRepository,
            JsonMapper objectMapper,
            Outbox outbox) {

        this.tripRepository = tripRepository;
        this.userRepository = userRepository;
        this.tripMemberRepository = tripMemberRepository;
        this.objectMapper = objectMapper;
        this.outbox = outbox;
    }

    @Transactional
    public TripResponse createTrip(
            String authenticatedEmail,
            CreateTripRequest request) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException(
                    "End date cannot be before start date");
        }

        Trip trip = new Trip();

        trip.setUserId(user.getId());
        trip.setTitle(request.getTitle());
        trip.setDestination(request.getDestination());
        trip.setCountry(request.getCountry());
        trip.setOrigin(request.getOrigin());
        trip.setStartDate(request.getStartDate());
        trip.setEndDate(request.getEndDate());
        trip.setTravelerCount(request.getTravelerCount());
        trip.setEstimatedBudget(request.getEstimatedBudget());
        trip.setCurrency(currencyOrDefault(request.getCurrency()));
        trip.setTravelStyle(request.getTravelStyle());
        trip.setStatus(Trip.PLANNING);

        try {
            trip.setPlanningRequirements(
                    request.getPlanningRequirements() == null
                            ? null
                            : objectMapper.writeValueAsString(
                                    request.getPlanningRequirements()));
        } catch (JacksonException e) {
            throw new IllegalArgumentException(
                    "Invalid planning requirements", e);
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        trip.setCreatedAt(now);
        trip.setUpdatedAt(now);

        Trip savedTrip = tripRepository.save(trip);
        tripMemberRepository.save(new TripMember(
                savedTrip.getId(), user.getId(), TripRole.OWNER));

        return convertToResponse(savedTrip);
    }

    private String currencyOrDefault(String currency) {
        return currency == null || currency.isBlank()
                ? DEFAULT_CURRENCY
                : currency.trim().toUpperCase();
    }

    private TripResponse convertToResponse(Trip trip) {

        TripResponse response = new TripResponse();

        response.setId(trip.getId());
        response.setUserId(trip.getUserId());
        response.setTitle(trip.getTitle());
        response.setDestination(trip.getDestination());
        response.setCountry(trip.getCountry());
        response.setOrigin(trip.getOrigin());
        response.setStartDate(trip.getStartDate());
        response.setEndDate(trip.getEndDate());
        response.setTravelerCount(trip.getTravelerCount());
        response.setEstimatedBudget(trip.getEstimatedBudget());
        response.setCurrency(trip.getCurrency());
        response.setTravelStyle(trip.getTravelStyle());
        response.setStatus(trip.getStatus());

        try {
            response.setPlanningRequirements(
                    trip.getPlanningRequirements() == null
                            ? null
                            : objectMapper.readValue(
                                    trip.getPlanningRequirements(),
                                    new TypeReference<java.util.Map<String, Object>>() {
                                    }));
        } catch (JacksonException e) {
            throw new IllegalStateException(
                    "Could not read planning requirements", e);
        }

        response.setCreatedAt(trip.getCreatedAt());
        response.setUpdatedAt(trip.getUpdatedAt());

        return response;
    }
    
    @Transactional(readOnly = true)
    public List<TripResponse> getMyTrips(String authenticatedEmail) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        List<Trip> trips = tripRepository.findAllForMember(user.getId());

        return trips.stream()
                .map(this::convertToResponse)
                .toList();
    }
    
    @Transactional(readOnly = true)
    public TripResponse getTripById(String authenticatedEmail, Long tripId) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Trip trip = tripRepository.findViewable(tripId, user.getId())
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));

        return convertToResponse(trip);
    }
    
    @Transactional
    public TripResponse updateTrip(String authenticatedEmail, Long tripId, CreateTripRequest request) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Trip trip = tripRepository.findEditable(tripId, user.getId())
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));

        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("End date cannot be before start date");
        }

        trip.setTitle(request.getTitle());
        trip.setDestination(request.getDestination());
        trip.setCountry(request.getCountry());
        trip.setOrigin(request.getOrigin());
        trip.setStartDate(request.getStartDate());
        trip.setEndDate(request.getEndDate());
        trip.setTravelerCount(request.getTravelerCount());
        trip.setEstimatedBudget(request.getEstimatedBudget());
        trip.setCurrency(currencyOrDefault(request.getCurrency()));
        trip.setTravelStyle(request.getTravelStyle());

        try {
            trip.setPlanningRequirements(
                    request.getPlanningRequirements() == null
                            ? null
                            : objectMapper.writeValueAsString(request.getPlanningRequirements())
            );
        } catch (JacksonException e) {
            throw new RuntimeException("Failed to serialize planning requirements", e);
        }

        trip.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));

        Trip updatedTrip = tripRepository.save(trip);

        return convertToResponse(updatedTrip);
    }
    
    @Transactional
    public void deleteTrip(String authenticatedEmail, Long tripId) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Trip trip = tripRepository.findOwned(tripId, user.getId())
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));

        if (Trip.BOOKING.equals(trip.getStatus()) || Trip.BOOKED.equals(trip.getStatus())) {
            throw new ConflictException("Cancel the bookings before deleting this trip.");
        }

        // The same topic as bookings, so that it arrives after them.
        outbox.add(Outbox.BOOKING_TOPIC, "TripDeleted", tripId, Map.of());
        tripRepository.delete(trip);
    }

}
