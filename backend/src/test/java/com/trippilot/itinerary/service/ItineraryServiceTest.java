
package com.trippilot.itinerary.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.itinerary.dto.*;
import com.trippilot.itinerary.entity.*;
import com.trippilot.itinerary.repository.*;
import com.trippilot.travel.TravelOfferRepository;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.repository.*;
import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserRepository;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ItineraryServiceTest {

    @Mock
    private ItineraryRepository itineraryRepository;

    @Mock
    private ItineraryDayRepository itineraryDayRepository;

    @Mock
    private ItineraryItemRepository itineraryItemRepository;

    @Mock
    private TripRepository tripRepository;

    @Mock
    private TripActivityRepository tripActivityRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TravelOfferRepository travelOfferRepository;

    private ItineraryService itineraryService;

    @BeforeEach
    void setUp() {

        itineraryService = new ItineraryService(
                itineraryRepository,
                itineraryDayRepository,
                itineraryItemRepository,
                tripRepository,
                tripActivityRepository,
                userRepository,
                travelOfferRepository,
                new JsonMapper()
        );
    }

    @Test
    void shouldCreateItinerarySuccessfully() {

        // Arrange
        String email = "testuser@example.com";
        Long tripId = 1L;

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        Trip trip = new Trip();
        trip.setId(tripId);
        trip.setUserId(1L);
        trip.setTitle("Manali Vacation");
        trip.setStartDate(LocalDate.of(2027, 1, 10));
        trip.setEndDate(LocalDate.of(2027, 1, 14));

        CreateItineraryWithDaysRequest request =
                new CreateItineraryWithDaysRequest();

        request.setTitle("Manali Adventure");
        request.setSummary("A memorable mountain vacation");
        request.setCurrency("INR");

        CreateItineraryDayRequest dayRequest =
                new CreateItineraryDayRequest();

        dayRequest.setDayNumber(1);
        dayRequest.setItineraryDate(LocalDate.of(2027, 1, 10));
        dayRequest.setTitle("Local Exploration");

        CreateItineraryItemRequest itemRequest =
                new CreateItineraryItemRequest();

        itemRequest.setItemType("ATTRACTION");
        itemRequest.setTitle("Hadimba Temple");
        itemRequest.setStartTime(LocalTime.of(10, 0));
        itemRequest.setEndTime(LocalTime.of(11, 30));
        itemRequest.setEstimatedCost(new BigDecimal("100.00"));
        itemRequest.setCurrency("INR");
        itemRequest.setCostSource("ESTIMATE");
        itemRequest.setSortOrder(0);

        dayRequest.setItems(List.of(itemRequest));
        request.setDays(List.of(dayRequest));

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findEditable(tripId, 1L))
                .thenReturn(Optional.of(trip));

        when(itineraryRepository
                .findTopByTripIdOrderByVersionDesc(tripId))
                .thenReturn(Optional.empty());

        when(itineraryRepository.save(any(Itinerary.class)))
                .thenAnswer(invocation -> {
                    Itinerary itinerary = invocation.getArgument(0);
                    itinerary.setId(10L);
                    return itinerary;
                });

        when(itineraryDayRepository.save(any(ItineraryDay.class)))
                .thenAnswer(invocation -> {
                    ItineraryDay day = invocation.getArgument(0);
                    day.setId(20L);
                    return day;
                });

        when(itineraryDayRepository
                .findAllByItineraryIdOrderByDayNumberAsc(10L))
                .thenAnswer(invocation -> {
                    ItineraryDay day = new ItineraryDay();
                    day.setId(20L);
                    day.setItineraryId(10L);
                    day.setDayNumber(1);
                    day.setTitle("Local Exploration");
                    day.setItineraryDate(
                            LocalDate.of(2027, 1, 10));
                    day.setEstimatedCost(new BigDecimal("100.00"));
                    return List.of(day);
                });

        when(itineraryItemRepository
                .findAllByDayIdOrderBySortOrderAsc(20L))
                .thenReturn(List.of());

        // Act
        ItineraryResponse result =
                itineraryService.createItinerary(
                        email, tripId, request);

        // Assert
        assertNotNull(result);
        assertEquals(10L, result.getId());
        assertEquals(tripId, result.getTripId());
        assertEquals(1, result.getVersion());
        assertEquals("DRAFT", result.getStatus());
        assertEquals("Manali Adventure", result.getTitle());
        assertEquals("MANUAL", result.getGenerationSource());
        assertEquals("INR", result.getCurrency());

        assertEquals(
                new BigDecimal("100.00"),
                result.getTotalEstimatedCost());

        assertEquals(1, result.getDays().size());
        assertEquals(
                "Local Exploration",
                result.getDays().get(0).getTitle());

        verify(userRepository).findByEmail(email);
        verify(tripRepository).findEditable(tripId, 1L);
        verify(itineraryRepository).save(any(Itinerary.class));
        verify(itineraryDayRepository).save(any(ItineraryDay.class));
        verify(itineraryItemRepository).save(any(ItineraryItem.class));
    }
    

@Test
void shouldAssignNextVersionWhenItineraryAlreadyExists() {

    // Arrange
    String email = "testuser@example.com";
    Long tripId = 1L;

    User user = new User();
    user.setId(1L);
    user.setEmail(email);

    Trip trip = new Trip();
    trip.setId(tripId);
    trip.setUserId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();

    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setItineraryDate(LocalDate.of(2027, 1, 10));
    day.setItems(List.of());

    request.setDays(List.of(day));

    Itinerary existingItinerary = new Itinerary();
    existingItinerary.setVersion(1);

    when(userRepository.findByEmail(email))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(tripId, 1L))
            .thenReturn(Optional.of(trip));

    when(itineraryRepository.findTopByTripIdOrderByVersionDesc(tripId))
            .thenReturn(Optional.of(existingItinerary));

    when(itineraryRepository.save(any(Itinerary.class)))
            .thenAnswer(invocation -> {
                Itinerary saved = invocation.getArgument(0);
                saved.setId(11L);
                return saved;
            });

    when(itineraryDayRepository.save(any(ItineraryDay.class)))
            .thenAnswer(invocation -> {
                ItineraryDay saved = invocation.getArgument(0);
                saved.setId(21L);
                return saved;
            });

    when(itineraryDayRepository
            .findAllByItineraryIdOrderByDayNumberAsc(11L))
            .thenReturn(List.of());

    // Act
    ItineraryResponse result =
            itineraryService.createItinerary(email, tripId, request);

    // Assert
    assertEquals(2, result.getVersion());

    verify(itineraryRepository).findTopByTripIdOrderByVersionDesc(tripId);
}


@Test
void shouldRejectItineraryDateOutsideTripPeriod() {

    // Arrange
    String email = "testuser@example.com";
    Long tripId = 1L;

    User user = new User();
    user.setId(1L);
    user.setEmail(email);

    Trip trip = new Trip();
    trip.setId(tripId);
    trip.setUserId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();

    request.setTitle("Invalid Date Itinerary");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setItineraryDate(LocalDate.of(2027, 1, 15));

    request.setDays(List.of(day));

    when(userRepository.findByEmail(email))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(tripId, 1L))
            .thenReturn(Optional.of(trip));

    // Act & Assert
    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(email, tripId, request)
    );

    assertEquals(
            "Itinerary date does not match the trip date for day 1",
            exception.getMessage()
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
}

@Test
void shouldRejectTripActivityNotBelongingToTrip() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setItineraryDate(LocalDate.of(2027, 1, 10));

    CreateItineraryItemRequest item = new CreateItineraryItemRequest();
    item.setTripActivityId(999L);
    item.setItemType("ATTRACTION");
    item.setTitle("Hadimba Temple");
    item.setCurrency("INR");

    day.setItems(List.of(item));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));
    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));
    when(tripActivityRepository.findByIdAndTripId(999L, 1L))
            .thenReturn(Optional.empty());

    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    assertEquals(
            "Referenced attraction does not belong to this trip",
            exception.getMessage()
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectOverlappingActivities() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setItineraryDate(LocalDate.of(2027, 1, 10));

    CreateItineraryItemRequest item1 = new CreateItineraryItemRequest();
    item1.setItemType("ATTRACTION");
    item1.setTitle("Hadimba Temple");
    item1.setStartTime(LocalTime.of(10, 0));
    item1.setEndTime(LocalTime.of(12, 0));
    item1.setCurrency("INR");

    CreateItineraryItemRequest item2 = new CreateItineraryItemRequest();
    item2.setItemType("ATTRACTION");
    item2.setTitle("Manu Temple");
    item2.setStartTime(LocalTime.of(11, 0));
    item2.setEndTime(LocalTime.of(13, 0));
    item2.setCurrency("INR");

    day.setItems(List.of(item1, item2));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));
    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectItemWithDifferentCurrency() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setItineraryDate(LocalDate.of(2027, 1, 10));

    CreateItineraryItemRequest item = new CreateItineraryItemRequest();
    item.setItemType("ATTRACTION");
    item.setTitle("Hadimba Temple");
    item.setCurrency("USD");

    day.setItems(List.of(item));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));
    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectDayNumberOutsideTripDuration() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(6);

    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));
    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
}

@Test
void shouldCalculateTotalCostFromItemCostsWhenDayCostIsNull() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setItineraryDate(LocalDate.of(2027, 1, 10));

    CreateItineraryItemRequest item1 = new CreateItineraryItemRequest();
    item1.setItemType("ATTRACTION");
    item1.setTitle("Hadimba Temple");
    item1.setEstimatedCost(new BigDecimal("100.00"));
    item1.setCurrency("INR");

    CreateItineraryItemRequest item2 = new CreateItineraryItemRequest();
    item2.setItemType("FOOD");
    item2.setTitle("Lunch");
    item2.setEstimatedCost(new BigDecimal("250.00"));
    item2.setCurrency("INR");

    day.setItems(List.of(item1, item2));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));
    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));
    when(itineraryRepository.findTopByTripIdOrderByVersionDesc(1L))
            .thenReturn(Optional.empty());

    when(itineraryRepository.save(any(Itinerary.class)))
            .thenAnswer(invocation -> {
                Itinerary itinerary = invocation.getArgument(0);
                itinerary.setId(10L);
                return itinerary;
            });

    when(itineraryDayRepository.save(any(ItineraryDay.class)))
            .thenAnswer(invocation -> {
                ItineraryDay savedDay = invocation.getArgument(0);
                savedDay.setId(20L);
                return savedDay;
            });

    ItineraryDay responseDay = new ItineraryDay();
    responseDay.setId(20L);
    responseDay.setItineraryId(10L);
    responseDay.setDayNumber(1);

    ItineraryItem savedItem1 = new ItineraryItem();
    savedItem1.setId(30L);
    savedItem1.setDayId(20L);
    savedItem1.setItemType("ATTRACTION");
    savedItem1.setTitle("Hadimba Temple");
    savedItem1.setEstimatedCost(new BigDecimal("100.00"));
    savedItem1.setCurrency("INR");

    ItineraryItem savedItem2 = new ItineraryItem();
    savedItem2.setId(31L);
    savedItem2.setDayId(20L);
    savedItem2.setItemType("FOOD");
    savedItem2.setTitle("Lunch");
    savedItem2.setEstimatedCost(new BigDecimal("250.00"));
    savedItem2.setCurrency("INR");

    when(itineraryDayRepository.findAllByItineraryIdOrderByDayNumberAsc(10L))
            .thenReturn(List.of(responseDay));

    when(itineraryItemRepository.findAllByDayIdOrderBySortOrderAsc(20L))
            .thenReturn(List.of(savedItem1, savedItem2));

    ItineraryResponse response = itineraryService.createItinerary(
            "test@example.com", 1L, request
    );

    assertEquals(
            0,
            new BigDecimal("350.00").compareTo(response.getTotalEstimatedCost())
    );

    verify(itineraryItemRepository, times(2)).save(any(ItineraryItem.class));
}

@Test
void shouldPreferDayCostWithoutDoubleCountingItemCosts() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setItineraryDate(LocalDate.of(2027, 1, 10));
    day.setEstimatedCost(new BigDecimal("1000.00"));

    CreateItineraryItemRequest item1 = new CreateItineraryItemRequest();
    item1.setItemType("ATTRACTION");
    item1.setTitle("Hadimba Temple");
    item1.setEstimatedCost(new BigDecimal("200.00"));
    item1.setCurrency("INR");

    CreateItineraryItemRequest item2 = new CreateItineraryItemRequest();
    item2.setItemType("FOOD");
    item2.setTitle("Lunch");
    item2.setEstimatedCost(new BigDecimal("300.00"));
    item2.setCurrency("INR");

    day.setItems(List.of(item1, item2));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    when(itineraryRepository.findTopByTripIdOrderByVersionDesc(1L))
            .thenReturn(Optional.empty());

    when(itineraryRepository.save(any(Itinerary.class)))
            .thenAnswer(invocation -> {
                Itinerary itinerary = invocation.getArgument(0);
                itinerary.setId(10L);
                return itinerary;
            });

    when(itineraryDayRepository.save(any(ItineraryDay.class)))
            .thenAnswer(invocation -> {
                ItineraryDay savedDay = invocation.getArgument(0);
                savedDay.setId(20L);
                return savedDay;
            });

    ItineraryDay responseDay = new ItineraryDay();
    responseDay.setId(20L);
    responseDay.setItineraryId(10L);
    responseDay.setDayNumber(1);
    responseDay.setEstimatedCost(new BigDecimal("1000.00"));

    when(itineraryDayRepository
            .findAllByItineraryIdOrderByDayNumberAsc(10L))
            .thenReturn(List.of(responseDay));

    when(itineraryItemRepository
            .findAllByDayIdOrderBySortOrderAsc(20L))
            .thenReturn(List.of());

    ItineraryResponse response = itineraryService.createItinerary(
            "test@example.com", 1L, request
    );

    assertEquals(
            0,
            new BigDecimal("1000.00")
                    .compareTo(response.getTotalEstimatedCost())
    );

    verify(itineraryItemRepository, times(2))
            .save(any(ItineraryItem.class));
}

@Test
void shouldRejectTripNotOwnedByUser() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(99L, 1L))
            .thenReturn(Optional.empty());

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();

    assertThrows(
            TripNotFoundException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 99L, request
            )
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectItemWhenEndTimeIsBeforeStartTime() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);

    CreateItineraryItemRequest item = new CreateItineraryItemRequest();
    item.setItemType("ATTRACTION");
    item.setTitle("Hadimba Temple");
    item.setStartTime(LocalTime.of(12, 0));
    item.setEndTime(LocalTime.of(10, 0));
    item.setCurrency("INR");

    day.setItems(List.of(item));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    assertEquals(
            "Item end time cannot be before start time",
            exception.getMessage()
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectItemWithIncompleteCoordinates() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);

    CreateItineraryItemRequest item = new CreateItineraryItemRequest();
    item.setItemType("ATTRACTION");
    item.setTitle("Hadimba Temple");
    item.setLatitude(new BigDecimal("32.2432"));
    item.setCurrency("INR");

    day.setItems(List.of(item));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    assertEquals(
            "Latitude and longitude must be provided together",
            exception.getMessage()
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectItemWithInvalidLatitude() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);

    CreateItineraryItemRequest item = new CreateItineraryItemRequest();
    item.setItemType("ATTRACTION");
    item.setTitle("Hadimba Temple");
    item.setLatitude(new BigDecimal("95.0000"));
    item.setLongitude(new BigDecimal("77.0000"));
    item.setCurrency("INR");

    day.setItems(List.of(item));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectItemWithInvalidLongitude() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);

    CreateItineraryItemRequest item = new CreateItineraryItemRequest();
    item.setItemType("ATTRACTION");
    item.setTitle("Hadimba Temple");
    item.setLatitude(new BigDecimal("32.2432"));
    item.setLongitude(new BigDecimal("190.0000"));
    item.setCurrency("INR");

    day.setItems(List.of(item));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    assertEquals(
            "Longitude must be between -180 and 180",
            exception.getMessage()
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectItemWithNegativeEstimatedCost() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);

    CreateItineraryItemRequest item = new CreateItineraryItemRequest();
    item.setItemType("ATTRACTION");
    item.setTitle("Hadimba Temple");
    item.setEstimatedCost(new BigDecimal("-100.00"));
    item.setCurrency("INR");

    day.setItems(List.of(item));
    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    assertEquals(
            "Item estimated cost cannot be negative",
            exception.getMessage()
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

@Test
void shouldRejectDayWithNegativeEstimatedCost() {
    User user = new User();
    user.setId(1L);
    user.setEmail("test@example.com");

    Trip trip = new Trip();
    trip.setId(1L);
    trip.setStartDate(LocalDate.of(2027, 1, 10));
    trip.setEndDate(LocalDate.of(2027, 1, 14));

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();
    request.setTitle("Manali Adventure");
    request.setCurrency("INR");

    CreateItineraryDayRequest day = new CreateItineraryDayRequest();
    day.setDayNumber(1);
    day.setEstimatedCost(new BigDecimal("-500.00"));
    day.setItems(List.of());

    request.setDays(List.of(day));

    when(userRepository.findByEmail("test@example.com"))
            .thenReturn(Optional.of(user));

    when(tripRepository.findEditable(1L, 1L))
            .thenReturn(Optional.of(trip));

    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "test@example.com", 1L, request
            )
    );

    assertEquals(
            "Day estimated cost cannot be negative",
            exception.getMessage()
    );

    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
}

@Test
void shouldRejectWhenUserDoesNotExist() {
    when(userRepository.findByEmail("unknown@example.com"))
            .thenReturn(Optional.empty());

    CreateItineraryWithDaysRequest request =
            new CreateItineraryWithDaysRequest();

    IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> itineraryService.createItinerary(
                    "unknown@example.com", 1L, request
            )
    );

    assertEquals("User not found", exception.getMessage());

    verify(tripRepository, never()).findEditable(anyLong(), anyLong());
    verify(itineraryRepository, never()).save(any(Itinerary.class));
    verify(itineraryDayRepository, never()).save(any(ItineraryDay.class));
    verify(itineraryItemRepository, never()).save(any(ItineraryItem.class));
}

}
