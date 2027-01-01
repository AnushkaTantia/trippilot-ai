
package com.trippilot.itinerary.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.itinerary.dto.CreateItineraryDayRequest;
import com.trippilot.itinerary.dto.CreateItineraryItemRequest;
import com.trippilot.itinerary.dto.CreateItineraryWithDaysRequest;
import com.trippilot.itinerary.dto.ItineraryDayResponse;
import com.trippilot.itinerary.dto.ItineraryItemResponse;
import com.trippilot.itinerary.dto.ItineraryResponse;
import com.trippilot.itinerary.entity.Itinerary;
import com.trippilot.itinerary.entity.ItineraryDay;
import com.trippilot.itinerary.entity.ItineraryItem;
import com.trippilot.itinerary.repository.ItineraryDayRepository;
import com.trippilot.itinerary.repository.ItineraryItemRepository;
import com.trippilot.itinerary.repository.ItineraryRepository;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.Taxes;
import com.trippilot.travel.TravelOffer;
import com.trippilot.travel.TravelOfferRepository;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.repository.TripActivityRepository;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserRepository;

import tools.jackson.databind.json.JsonMapper;

@Service
public class ItineraryService {

    private static final String MANUAL_SOURCE = "MANUAL";

    private final ItineraryRepository itineraryRepository;
    private final ItineraryDayRepository itineraryDayRepository;
    private final ItineraryItemRepository itineraryItemRepository;
    private final TripRepository tripRepository;
    private final TripActivityRepository tripActivityRepository;
    private final UserRepository userRepository;
    private final TravelOfferRepository travelOfferRepository;
    private final JsonMapper json;

    public ItineraryService(
            ItineraryRepository itineraryRepository,
            ItineraryDayRepository itineraryDayRepository,
            ItineraryItemRepository itineraryItemRepository,
            TripRepository tripRepository,
            TripActivityRepository tripActivityRepository,
            UserRepository userRepository,
            TravelOfferRepository travelOfferRepository,
            JsonMapper json) {

        this.itineraryRepository = itineraryRepository;
        this.itineraryDayRepository = itineraryDayRepository;
        this.itineraryItemRepository = itineraryItemRepository;
        this.tripRepository = tripRepository;
        this.tripActivityRepository = tripActivityRepository;
        this.userRepository = userRepository;
        this.travelOfferRepository = travelOfferRepository;
        this.json = json;
    }

    @Transactional
    public ItineraryResponse createItinerary(
            String authenticatedEmail,
            Long tripId,
            CreateItineraryWithDaysRequest request) {

        return createItinerary(authenticatedEmail, tripId, request, MANUAL_SOURCE);
    }

    /** The newest version of a trip's itinerary, for anyone who can see the trip. */
    @Transactional(readOnly = true)
    public Optional<ItineraryResponse> findLatest(String authenticatedEmail, Long tripId) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        tripRepository.findViewable(tripId, user.getId())
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));

        return itineraryRepository.findTopByTripIdOrderByVersionDesc(tripId)
                .map(this::convertToResponse);
    }

    @Transactional
    public ItineraryResponse createItinerary(
            String authenticatedEmail,
            Long tripId,
            CreateItineraryWithDaysRequest request,
            String generationSource) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        Trip trip = tripRepository.findEditable(
                tripId, user.getId())
                .orElseThrow(() ->
                        new TripNotFoundException("Trip not found"));

        validateRequest(trip, request);

        int nextVersion = itineraryRepository
                .findTopByTripIdOrderByVersionDesc(tripId)
                .map(itinerary -> itinerary.getVersion() + 1)
                .orElse(1);

        Itinerary itinerary = new Itinerary();

        itinerary.setTripId(tripId);
        itinerary.setVersion(nextVersion);
        itinerary.setStatus("DRAFT");
        itinerary.setTitle(request.getTitle().trim());
        itinerary.setSummary(request.getSummary());
        itinerary.setGenerationSource(generationSource);
        itinerary.setModelName(null);
        itinerary.setCurrency(request.getCurrency().trim().toUpperCase());

        BigDecimal totalCost = BigDecimal.ZERO;

        Itinerary savedItinerary = itineraryRepository.save(itinerary);

        for (CreateItineraryDayRequest dayRequest : request.getDays()) {

            ItineraryDay day = new ItineraryDay();

            day.setItineraryId(savedItinerary.getId());
            day.setDayNumber(dayRequest.getDayNumber());
            day.setItineraryDate(dayRequest.getItineraryDate());
            day.setTitle(dayRequest.getTitle());
            day.setDescription(dayRequest.getDescription());
            day.setEstimatedCost(dayRequest.getEstimatedCost());

            ItineraryDay savedDay = itineraryDayRepository.save(day);

            BigDecimal dayCost = dayRequest.getEstimatedCost();

            if (dayRequest.getItems() != null) {

                for (CreateItineraryItemRequest itemRequest
                        : dayRequest.getItems()) {

                    ItineraryItem item = new ItineraryItem();

                    item.setDayId(savedDay.getId());
                    item.setTripActivityId(
                            itemRequest.getTripActivityId());
                    item.setItemType(
                            itemRequest.getItemType().trim().toUpperCase());
                    item.setTitle(itemRequest.getTitle().trim());
                    item.setDescription(itemRequest.getDescription());
                    item.setStartTime(itemRequest.getStartTime());
                    item.setEndTime(itemRequest.getEndTime());
                    item.setLocationName(itemRequest.getLocationName());
                    item.setFormattedAddress(
                            itemRequest.getFormattedAddress());
                    item.setLatitude(itemRequest.getLatitude());
                    item.setLongitude(itemRequest.getLongitude());
                    item.setEstimatedCost(itemRequest.getEstimatedCost());
                    item.setCurrency(
                            itemRequest.getCurrency().trim().toUpperCase());
                    item.setCostSource(
                            itemRequest.getCostSource().trim().toUpperCase());
                    item.setSortOrder(itemRequest.getSortOrder());

                    itineraryItemRepository.save(item);

                    if (dayCost == null
                            && itemRequest.getEstimatedCost() != null) {

                        dayCost = BigDecimal.ZERO;
                    }

                    if (dayRequest.getEstimatedCost() == null
                            && itemRequest.getEstimatedCost() != null) {

                        dayCost = dayCost.add(
                                itemRequest.getEstimatedCost());
                    }
                }
            }

            if (dayCost != null) {
                totalCost = totalCost.add(dayCost);
            }
        }

        savedItinerary.setTotalEstimatedCost(totalCost);


        return convertToResponse(savedItinerary);
    }

    private void validateRequest(
            Trip trip,
            CreateItineraryWithDaysRequest request) {

        if (request == null || request.getDays() == null
                || request.getDays().isEmpty()) {

            throw new IllegalArgumentException(
                    "An itinerary must contain at least one day");
        }

        if (request.getTitle() == null
                || request.getTitle().isBlank()) {

            throw new IllegalArgumentException(
                    "Itinerary title is required");
        }

        if (request.getCurrency() == null
                || !request.getCurrency().matches("[A-Za-z]{3}")) {

            throw new IllegalArgumentException(
                    "Currency must be a valid 3-letter currency code");
        }

        long tripDuration = ChronoUnit.DAYS.between(
                trip.getStartDate(), trip.getEndDate()) + 1;

        Set<Integer> dayNumbers = new HashSet<>();

        for (CreateItineraryDayRequest day : request.getDays()) {

            if (day.getDayNumber() == null
                    || day.getDayNumber() < 1
                    || day.getDayNumber() > tripDuration) {

                throw new IllegalArgumentException(
                        "Invalid itinerary day number");
            }

            if (!dayNumbers.add(day.getDayNumber())) {
                throw new IllegalArgumentException(
                        "Duplicate itinerary day number: "
                                + day.getDayNumber());
            }

            LocalDate expectedDate = trip.getStartDate()
                    .plusDays(day.getDayNumber() - 1);

            if (day.getItineraryDate() != null
                    && !day.getItineraryDate().equals(expectedDate)) {

                throw new IllegalArgumentException(
                        "Itinerary date does not match the trip date "
                                + "for day " + day.getDayNumber());
            }

            validateDayCost(day);
            validateItems(trip.getId(), request.getCurrency(), day);
        }
    }

    private void validateDayCost(CreateItineraryDayRequest day) {

        if (day.getEstimatedCost() != null
                && day.getEstimatedCost().compareTo(BigDecimal.ZERO) < 0) {

            throw new IllegalArgumentException(
                    "Day estimated cost cannot be negative");
        }
    }

    private void validateItems(
            Long tripId,
            String itineraryCurrency,
            CreateItineraryDayRequest day) {

        List<CreateItineraryItemRequest> items = day.getItems();

        if (items == null) {
            return;
        }

        List<CreateItineraryItemRequest> timedItems = new ArrayList<>();

        for (CreateItineraryItemRequest item : items) {

            if (item.getTitle() == null || item.getTitle().isBlank()) {
                throw new IllegalArgumentException(
                        "Itinerary item title is required");
            }

            if (item.getStartTime() != null
                    && item.getEndTime() != null
                    && item.getEndTime().isBefore(item.getStartTime())) {

                throw new IllegalArgumentException(
                        "Item end time cannot be before start time");
            }

            if ((item.getLatitude() == null)
                    != (item.getLongitude() == null)) {

                throw new IllegalArgumentException(
                        "Latitude and longitude must be provided together");
            }
            
            if (item.getLatitude() != null
                    && (item.getLatitude().compareTo(new BigDecimal("-90")) < 0
                    || item.getLatitude().compareTo(new BigDecimal("90")) > 0)) {

                throw new IllegalArgumentException(
                        "Latitude must be between -90 and 90");
            }

            if (item.getLongitude() != null
                    && (item.getLongitude().compareTo(new BigDecimal("-180")) < 0
                    || item.getLongitude().compareTo(new BigDecimal("180")) > 0)) {

                throw new IllegalArgumentException(
                        "Longitude must be between -180 and 180");
            }

            if (item.getEstimatedCost() != null
                    && item.getEstimatedCost()
                            .compareTo(BigDecimal.ZERO) < 0) {

                throw new IllegalArgumentException(
                        "Item estimated cost cannot be negative");
            }

            if (item.getCurrency() == null
                    || !item.getCurrency().equalsIgnoreCase(
                            itineraryCurrency)) {

                throw new IllegalArgumentException(
                        "All item currencies must match itinerary currency");
            }

            if (item.getTripActivityId() != null
                    && tripActivityRepository.findByIdAndTripId(
                            item.getTripActivityId(), tripId).isEmpty()) {

                throw new IllegalArgumentException(
                        "Referenced attraction does not belong to this trip");
            }

            if (item.getStartTime() != null
                    && item.getEndTime() != null) {

                timedItems.add(item);
            }
        }

        validateNoOverlappingItems(timedItems);
    }

    private void validateNoOverlappingItems(
            List<CreateItineraryItemRequest> items) {

        for (int i = 0; i < items.size(); i++) {

            CreateItineraryItemRequest first = items.get(i);

            for (int j = i + 1; j < items.size(); j++) {

                CreateItineraryItemRequest second = items.get(j);

                boolean overlaps =
                        first.getStartTime().isBefore(second.getEndTime())
                        && second.getStartTime().isBefore(
                                first.getEndTime());

                if (overlaps) {
                    throw new IllegalArgumentException(
                            "Itinerary items cannot have overlapping times");
                }
            }
        }
    }

    private ItineraryResponse convertToResponse(Itinerary itinerary) {

        ItineraryResponse response = new ItineraryResponse();

        response.setId(itinerary.getId());
        response.setTripId(itinerary.getTripId());
        response.setVersion(itinerary.getVersion());
        response.setStatus(itinerary.getStatus());
        response.setTitle(itinerary.getTitle());
        response.setSummary(itinerary.getSummary());
        response.setGenerationSource(itinerary.getGenerationSource());
        response.setModelName(itinerary.getModelName());
        response.setTotalEstimatedCost(
                itinerary.getTotalEstimatedCost());
        response.setCurrency(itinerary.getCurrency());
        response.setCreatedAt(itinerary.getCreatedAt());
        response.setUpdatedAt(itinerary.getUpdatedAt());

        List<ItineraryDayResponse> days =
                itineraryDayRepository
                        .findAllByItineraryIdOrderByDayNumberAsc(
                                itinerary.getId())
                        .stream()
                        .map(this::convertDayToResponse)
                        .toList();

        response.setDays(days);
        response.setTaxes(taxes(itinerary.getId(), days));

        return response;
    }

    private BigDecimal taxes(Long itineraryId, List<ItineraryDayResponse> days) {
        Map<Long, TravelOffer> offers = travelOfferRepository.findAllInItinerary(itineraryId).stream()
                .collect(Collectors.toMap(TravelOffer::getId, Function.identity()));
        return days.stream().flatMap(day -> day.getItems().stream()).map(item -> {
            TravelOffer offer = offers.get(item.getTravelOfferId());
            return offer != null
                    ? Taxes.inside(offer.getType(), json.readValue(offer.getDetails(), Map.class),
                            item.getEstimatedCost())
                    : Taxes.inside(switch (item.getItemType()) {
                        case "CAB" -> OfferType.CAB;
                        case "MEAL" -> OfferType.RESTAURANT;
                        default -> null;
                    }, Map.of(), item.getEstimatedCost());
        }).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private ItineraryDayResponse convertDayToResponse(
            ItineraryDay day) {

        ItineraryDayResponse response = new ItineraryDayResponse();

        response.setId(day.getId());
        response.setItineraryId(day.getItineraryId());
        response.setDayNumber(day.getDayNumber());
        response.setItineraryDate(day.getItineraryDate());
        response.setTitle(day.getTitle());
        response.setDescription(day.getDescription());
        response.setEstimatedCost(day.getEstimatedCost());
        response.setCreatedAt(day.getCreatedAt());
        response.setUpdatedAt(day.getUpdatedAt());

        List<ItineraryItemResponse> items =
                itineraryItemRepository
                        .findAllByDayIdOrderBySortOrderAsc(day.getId())
                        .stream()
                        .map(this::convertItemToResponse)
                        .toList();

        response.setItems(items);

        return response;
    }

    private ItineraryItemResponse convertItemToResponse(
            ItineraryItem item) {

        ItineraryItemResponse response = new ItineraryItemResponse();

        response.setId(item.getId());
        response.setDayId(item.getDayId());
        response.setTripActivityId(item.getTripActivityId());
        response.setTravelOfferId(item.getTravelOfferId());
        response.setItemType(item.getItemType());
        response.setTitle(item.getTitle());
        response.setDescription(item.getDescription());
        response.setStartTime(item.getStartTime());
        response.setEndTime(item.getEndTime());
        response.setLocationName(item.getLocationName());
        response.setFormattedAddress(item.getFormattedAddress());
        response.setLatitude(item.getLatitude());
        response.setLongitude(item.getLongitude());
        response.setEstimatedCost(item.getEstimatedCost());
        response.setCurrency(item.getCurrency());
        response.setCostSource(item.getCostSource());
        response.setSortOrder(item.getSortOrder());
        response.setCreatedAt(item.getCreatedAt());
        response.setUpdatedAt(item.getUpdatedAt());

        return response;
    }
    
}
