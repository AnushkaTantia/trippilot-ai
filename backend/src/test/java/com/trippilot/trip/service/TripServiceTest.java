package com.trippilot.trip.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trippilot.trip.repository.TripRepository;
import com.trippilot.user.repository.UserRepository;

import tools.jackson.databind.json.JsonMapper;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.trippilot.trip.entity.Trip;
import com.trippilot.user.entity.User;
import com.trippilot.trip.dto.TripResponse;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import com.trippilot.common.exception.TripNotFoundException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import com.trippilot.trip.dto.CreateTripRequest;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class TripServiceTest {
	
	@Mock
    private TripRepository tripRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.trippilot.trip.repository.TripMemberRepository tripMemberRepository;

    private TripService tripService;

    @BeforeEach
    void setUp() {
        tripService = new TripService(
                tripRepository,
                userRepository,
                tripMemberRepository,
                JsonMapper.builder().build(),
                org.mockito.Mockito.mock(com.trippilot.events.Outbox.class)
        );
    }
    
    @Test
    void shouldRetrieveMyTripsSuccessfully() {

        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        Trip trip = new Trip();
        trip.setId(1L);
        trip.setUserId(1L);
        trip.setTitle("Winter Vacation");
        trip.setDestination("Manali");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findAllForMember(1L))
                .thenReturn(List.of(trip));

        // Act
        List<TripResponse> result = tripService.getMyTrips(email);

        // Assert
        assertEquals(1, result.size());
        assertEquals("Winter Vacation", result.get(0).getTitle());
        assertEquals("Manali", result.get(0).getDestination());
        
        verify(userRepository).findByEmail(email);
        verify(tripRepository).findAllForMember(1L);
    }
    
    @Test
    void shouldThrowExceptionWhenUserDoesNotExist() {

        // Arrange
        String email = "unknown@example.com";

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        // Act & Assert
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> tripService.getMyTrips(email)
        );

        assertEquals("User not found", exception.getMessage());
    }
    
    @Test
    void shouldCreateTripSuccessfully() {

        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        CreateTripRequest request = new CreateTripRequest();
        request.setTitle("Winter Vacation");
        request.setDestination("Manali");
        request.setCountry("India");
        request.setOrigin("Jamshedpur");
        request.setStartDate(LocalDate.of(2026, 12, 20));
        request.setEndDate(LocalDate.of(2026, 12, 25));
        request.setTravelerCount(2);
        request.setEstimatedBudget(new BigDecimal("45000"));
        request.setCurrency("INR");
        request.setTravelStyle("ADVENTURE");
        request.setPlanningRequirements(
                Map.of(
                        "interests", List.of("mountains", "snow"),
                        "notes", "Scenic and moderate activities"
                )
        );

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.save(any(Trip.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        TripResponse result = tripService.createTrip(email, request);

        // Assert
        assertEquals("Winter Vacation", result.getTitle());
        assertEquals("Manali", result.getDestination());
        assertEquals("India", result.getCountry());
        assertEquals("Jamshedpur", result.getOrigin());
        assertEquals(2, result.getTravelerCount());
        assertEquals(new BigDecimal("45000"), result.getEstimatedBudget());
        assertEquals("INR", result.getCurrency());
        assertEquals("ADVENTURE", result.getTravelStyle());
        assertEquals("PLANNING", result.getStatus());

        assertEquals(
                LocalDate.of(2026, 12, 20),
                result.getStartDate()
        );

        assertEquals(
                LocalDate.of(2026, 12, 25),
                result.getEndDate()
        );

        assertEquals(
                "Scenic and moderate activities",
                result.getPlanningRequirements().get("notes")
        );

        verify(tripRepository).save(any(Trip.class));
    }
    
    @Test
    void shouldRejectTripWhenEndDateIsBeforeStartDate() {

        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        CreateTripRequest request = new CreateTripRequest();
        request.setTitle("Invalid Trip");
        request.setDestination("Manali");
        request.setCountry("India");
        request.setOrigin("Jamshedpur");
        request.setStartDate(LocalDate.of(2026, 12, 25));
        request.setEndDate(LocalDate.of(2026, 12, 20));
        request.setTravelerCount(2);
        request.setEstimatedBudget(new BigDecimal("45000"));
        request.setCurrency("INR");
        request.setTravelStyle("ADVENTURE");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        // Act & Assert
        assertThrows(
                IllegalArgumentException.class,
                () -> tripService.createTrip(email, request)
        );

        // Verify invalid trip is not saved
        verifyNoInteractions(tripRepository);
    }
    
    @Test
    void shouldRetrieveTripByIdSuccessfully() {

        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        Trip trip = new Trip();
        trip.setId(1L);
        trip.setUserId(1L);
        trip.setTitle("Winter Vacation");
        trip.setDestination("Manali");
        trip.setCountry("India");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findViewable(1L, 1L))
                .thenReturn(Optional.of(trip));

        // Act
        TripResponse result = tripService.getTripById(email, 1L);

        // Assert
        assertEquals(1L, result.getId());
        assertEquals("Winter Vacation", result.getTitle());
        assertEquals("Manali", result.getDestination());
        assertEquals("India", result.getCountry());

        verify(tripRepository).findViewable(1L, 1L);
    }
    
    @Test
    void shouldThrowExceptionWhenTripDoesNotExistOrBelongToUser() {

        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findViewable(1L, 1L))
                .thenReturn(Optional.empty());

        // Act & Assert
        TripNotFoundException exception = assertThrows(
                TripNotFoundException.class,
                () -> tripService.getTripById(email, 1L)
        );

        assertEquals("Trip not found", exception.getMessage());

        verify(tripRepository).findViewable(1L, 1L);
    }
    
    @Test
    void shouldUpdateTripSuccessfully() {

        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        Trip existingTrip = new Trip();
        existingTrip.setId(1L);
        existingTrip.setUserId(1L);
        existingTrip.setTitle("Winter Vacation");
        existingTrip.setDestination("Manali");
        existingTrip.setCountry("India");

        CreateTripRequest request = new CreateTripRequest();
        request.setTitle("Winter Vacation Updated");
        request.setDestination("Shimla");
        request.setCountry("India");
        request.setOrigin("Jamshedpur");
        request.setStartDate(LocalDate.of(2026, 12, 20));
        request.setEndDate(LocalDate.of(2026, 12, 25));
        request.setTravelerCount(3);
        request.setEstimatedBudget(new BigDecimal("60000"));
        request.setCurrency("INR");
        request.setTravelStyle("ADVENTURE");
        request.setPlanningRequirements(
                Map.of("notes", "Updated trip requirements")
        );

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findEditable(1L, 1L))
                .thenReturn(Optional.of(existingTrip));

        when(tripRepository.save(any(Trip.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        TripResponse result = tripService.updateTrip(email, 1L, request);

        // Assert
        assertEquals("Winter Vacation Updated", result.getTitle());
        assertEquals("Shimla", result.getDestination());
        assertEquals(3, result.getTravelerCount());
        assertEquals(new BigDecimal("60000"), result.getEstimatedBudget());
        assertEquals("ADVENTURE", result.getTravelStyle());
        assertEquals(
                "Updated trip requirements",
                result.getPlanningRequirements().get("notes")
        );

        verify(tripRepository).findEditable(1L, 1L);
        verify(tripRepository).save(existingTrip);
    }
    
    @Test
    void shouldNotUpdateTripWhenItDoesNotBelongToUser() {

        // Arrange
        String email = "user2@example.com";

        User user = new User();
        user.setId(2L);
        user.setEmail(email);

        CreateTripRequest request = new CreateTripRequest();
        request.setTitle("Unauthorized Update");
        request.setDestination("Goa");
        request.setCountry("India");
        request.setOrigin("Raipur");
        request.setStartDate(LocalDate.of(2026, 12, 20));
        request.setEndDate(LocalDate.of(2026, 12, 25));
        request.setTravelerCount(2);
        request.setEstimatedBudget(new BigDecimal("50000"));
        request.setCurrency("INR");
        request.setTravelStyle("RELAXATION");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findEditable(1L, 2L))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                TripNotFoundException.class,
                () -> tripService.updateTrip(email, 1L, request)
        );
        
     // Verify ownership-scoped lookup was performed
        verify(tripRepository).findEditable(1L, 2L);

        // Verify the unauthorized trip was never saved
        verify(tripRepository, never()).save(any(Trip.class));
    }
    
    @Test
    void shouldDeleteTripSuccessfully() {

        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        Trip trip = new Trip();
        trip.setId(1L);
        trip.setUserId(1L);
        trip.setTitle("Winter Vacation");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findOwned(1L, 1L))
                .thenReturn(Optional.of(trip));

        // Act
        tripService.deleteTrip(email, 1L);

        // Assert
        verify(tripRepository).findOwned(1L, 1L);
        verify(tripRepository).delete(trip);
    }
    
    @Test
    void shouldNotDeleteTripWhenItDoesNotBelongToUser() {
        // Arrange
        String email = "user2@example.com";

        User user = new User();
        user.setId(2L);
        user.setEmail(email);

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findOwned(1L, 2L))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(TripNotFoundException.class,
                () -> tripService.deleteTrip(email, 1L));

        verify(tripRepository).findOwned(1L, 2L);

        // Ensure the trip was never deleted
        verify(tripRepository, never()).delete(any(Trip.class));
    }
    
    @Test
    void shouldRejectUpdateWhenEndDateIsBeforeStartDate() {
        // Arrange
        String email = "testuser@example.com";

        User user = new User();
        user.setId(1L);
        user.setEmail(email);

        Trip existingTrip = new Trip();
        existingTrip.setId(1L);
        existingTrip.setUserId(1L);
        existingTrip.setTitle("Winter Vacation");

        CreateTripRequest request = new CreateTripRequest();
        request.setTitle("Updated Winter Vacation");
        request.setDestination("Manali");
        request.setCountry("India");
        request.setOrigin("Jamshedpur");
        request.setStartDate(LocalDate.of(2026, 12, 25));
        request.setEndDate(LocalDate.of(2026, 12, 20));
        request.setTravelerCount(2);
        request.setEstimatedBudget(new BigDecimal("45000"));
        request.setCurrency("INR");
        request.setTravelStyle("ADVENTURE");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findEditable(1L, 1L))
                .thenReturn(Optional.of(existingTrip));

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> tripService.updateTrip(email, 1L, request));

        // Verify that the trip was not saved
        verify(tripRepository, never()).save(any(Trip.class));
    }
    
    @Test
    void shouldReturnEmptyListWhenUserHasNoTrips() {
        // Arrange
        String email = "newuser@example.com";

        User user = new User();
        user.setId(3L);
        user.setEmail(email);

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        when(tripRepository.findAllForMember(3L))
                .thenReturn(List.of());

        // Act
        List<TripResponse> result = tripService.getMyTrips(email);

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());

        verify(userRepository).findByEmail(email);
        verify(tripRepository).findAllForMember(3L);
    }
    
    @Test
    void shouldThrowExceptionWhenCreatingTripForNonExistingUser() {
        // Arrange
        String email = "unknownuser@example.com";

        CreateTripRequest request = new CreateTripRequest();
        request.setTitle("Vacation");
        request.setDestination("Goa");
        request.setCountry("India");
        request.setOrigin("Raipur");
        request.setStartDate(LocalDate.of(2027, 1, 10));
        request.setEndDate(LocalDate.of(2027, 1, 15));
        request.setTravelerCount(2);
        request.setEstimatedBudget(new BigDecimal("30000"));
        request.setCurrency("INR");
        request.setTravelStyle("RELAXATION");

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> tripService.createTrip(email, request));

        // Ensure no trip database operation was performed
        verifyNoInteractions(tripRepository);
    }
    
    @Test
    void shouldThrowExceptionWhenGettingTripForNonExistingUser() {
        // Arrange
        String email = "unknownuser@example.com";

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> tripService.getTripById(email, 1L));

        // No trip lookup should happen
        verifyNoInteractions(tripRepository);
    }
    
    @Test
    void shouldThrowExceptionWhenUpdatingTripForNonExistingUser() {
        // Arrange
        String email = "unknownuser@example.com";

        CreateTripRequest request = new CreateTripRequest();

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> tripService.updateTrip(email, 1L, request));

        // No trip repository operation should happen
        verifyNoInteractions(tripRepository);
    }
    
    @Test
    void shouldThrowExceptionWhenDeletingTripForNonExistingUser() {
        // Arrange
        String email = "unknownuser@example.com";

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> tripService.deleteTrip(email, 1L));

        // No trip repository operation should happen
        verifyNoInteractions(tripRepository);
    }

    @Test
    void shouldDefaultCurrencyWhenTripHasNoBudget() {
        User user = new User();
        user.setId(1L);
        when(userRepository.findByEmail("testuser@example.com"))
                .thenReturn(Optional.of(user));
        when(tripRepository.save(any(Trip.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreateTripRequest request = new CreateTripRequest();
        request.setTitle("No budget yet");
        request.setDestination("Goa");
        request.setStartDate(LocalDate.of(2027, 1, 10));
        request.setEndDate(LocalDate.of(2027, 1, 12));
        request.setTravelerCount(1);

        TripResponse response =
                tripService.createTrip("testuser@example.com", request);

        assertEquals("INR", response.getCurrency());
        assertNull(response.getPlanningRequirements());
    }
}
