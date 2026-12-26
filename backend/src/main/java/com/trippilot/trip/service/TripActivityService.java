
package com.trippilot.trip.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.trip.dto.AddTripActivitiesRequest;
import com.trippilot.trip.dto.CreateTripActivityRequest;
import com.trippilot.trip.dto.TripActivityResponse;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.entity.TripActivity;
import com.trippilot.trip.repository.TripActivityRepository;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserRepository;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TripActivityService {

    private static final Set<String> PROVIDERS = Set.of("GEOAPIFY", "OPENSTREETMAP", "TRIPPILOT");

    private final TripActivityRepository tripActivityRepository;
    private final TripRepository tripRepository;
    private final UserRepository userRepository;
    private final JsonMapper objectMapper;

    public TripActivityService(
            TripActivityRepository tripActivityRepository,
            TripRepository tripRepository,
            UserRepository userRepository,
            JsonMapper objectMapper) {

        this.tripActivityRepository = tripActivityRepository;
        this.tripRepository = tripRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public List<TripActivityResponse> addActivities(
            String authenticatedEmail,
            Long tripId,
            AddTripActivitiesRequest request) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        Trip trip = tripRepository.findEditable(
                tripId, user.getId())
                .orElseThrow(() ->
                        new TripNotFoundException("Trip not found"));

        List<TripActivity> savedActivities = new ArrayList<>();

        int nextSortOrder = tripActivityRepository
                .findTopByTripIdOrderBySortOrderDescIdDesc(tripId)
                .map(activity -> activity.getSortOrder() + 1)
                .orElse(0);

        for (CreateTripActivityRequest activityRequest
                : request.getActivities()) {

            String provider =
                    activityRequest.getProvider().trim().toUpperCase();

            if (!PROVIDERS.contains(provider)) {
                throw new IllegalArgumentException(
                        "Unsupported activity provider: " + provider);
            }

            String providerPlaceId =
                    activityRequest.getProviderPlaceId().trim();

            boolean alreadyExists =
                    tripActivityRepository
                            .existsByTripIdAndProviderAndProviderPlaceId(
                                    tripId, provider, providerPlaceId);

            if (alreadyExists) {
                continue;
            }

            TripActivity activity = new TripActivity();

            activity.setTripId(trip.getId());
            activity.setProvider(provider);
            activity.setProviderPlaceId(providerPlaceId);
            activity.setName(activityRequest.getName().trim());
            activity.setFormattedAddress(
                    activityRequest.getFormattedAddress());
            activity.setCity(activityRequest.getCity());
            activity.setState(activityRequest.getState());
            activity.setCountry(activityRequest.getCountry());
            activity.setLatitude(activityRequest.getLatitude());
            activity.setLongitude(activityRequest.getLongitude());

            try {
                activity.setCategories(
                        activityRequest.getCategories() == null
                                ? null
                                : objectMapper.writeValueAsString(
                                        activityRequest.getCategories()));
            } catch (JacksonException e) {
                throw new IllegalArgumentException(
                        "Invalid activity categories", e);
            }

            activity.setSourceName(activityRequest.getSourceName());
            activity.setAttribution(activityRequest.getAttribution());
            activity.setLicense(activityRequest.getLicense());

            activity.setSortOrder(nextSortOrder);

            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            activity.setCreatedAt(now);
            activity.setUpdatedAt(now);

            savedActivities.add(
                    tripActivityRepository.save(activity));

            nextSortOrder++;
        }

        return savedActivities.stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TripActivityResponse> getActivities(
            String authenticatedEmail,
            Long tripId) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        tripRepository.findViewable(tripId, user.getId())
                .orElseThrow(() ->
                        new TripNotFoundException("Trip not found"));

        return tripActivityRepository
                .findAllByTripIdOrderBySortOrderAscIdAsc(tripId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Transactional
    public void deleteActivity(
            String authenticatedEmail,
            Long tripId,
            Long activityId) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        tripRepository.findEditable(tripId, user.getId())
                .orElseThrow(() ->
                        new TripNotFoundException("Trip not found"));

        TripActivity activity =
                tripActivityRepository.findByIdAndTripId(
                        activityId, tripId)
                        .orElseThrow(() ->
                                new TripNotFoundException(
                                        "Activity not found"));

        tripActivityRepository.delete(activity);
    }

    private TripActivityResponse convertToResponse(
            TripActivity activity) {

        TripActivityResponse response = new TripActivityResponse();

        response.setId(activity.getId());
        response.setTripId(activity.getTripId());
        response.setProvider(activity.getProvider());
        response.setProviderPlaceId(activity.getProviderPlaceId());
        response.setName(activity.getName());
        response.setFormattedAddress(activity.getFormattedAddress());
        response.setCity(activity.getCity());
        response.setState(activity.getState());
        response.setCountry(activity.getCountry());
        response.setLatitude(activity.getLatitude());
        response.setLongitude(activity.getLongitude());

        try {
            response.setCategories(
                    activity.getCategories() == null
                            ? null
                            : objectMapper.readValue(
                                    activity.getCategories(),
                                    objectMapper.getTypeFactory()
                                            .constructCollectionType(
                                                    List.class,
                                                    String.class)));
        } catch (JacksonException e) {
            throw new IllegalStateException(
                    "Could not read activity categories", e);
        }

        response.setSourceName(activity.getSourceName());
        response.setAttribution(activity.getAttribution());
        response.setLicense(activity.getLicense());
        response.setSortOrder(activity.getSortOrder());
        response.setCreatedAt(activity.getCreatedAt());
        response.setUpdatedAt(activity.getUpdatedAt());

        return response;
    }
}
