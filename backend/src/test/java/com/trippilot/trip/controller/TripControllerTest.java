package com.trippilot.trip.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;

import com.trippilot.trip.dto.TripResponse;
import com.trippilot.trip.service.TripService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import org.springframework.security.oauth2.jwt.Jwt;

import com.trippilot.trip.dto.CreateTripRequest;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
public class TripControllerTest {
	
	 @Mock
	    private TripService tripService;

	    @InjectMocks
	    private TripController tripController;
	    
	    @Test
	    void shouldCreateTripSuccessfully() {
	        // Arrange
	        Jwt jwt = Jwt.withTokenValue("test-token")
	                .header("alg", "HS256")
	                .subject("testuser@example.com")
	                .build();

	        CreateTripRequest request = new CreateTripRequest();

	        TripResponse expectedResponse = new TripResponse();

	        when(tripService.createTrip(
	                eq("testuser@example.com"),
	                any(CreateTripRequest.class)))
	                .thenReturn(expectedResponse);

	        // Act
	        ResponseEntity<TripResponse> response =
	                tripController.createTrip(jwt, request);

	        // Assert
	        assertEquals(HttpStatus.CREATED, response.getStatusCode());
	        assertEquals(expectedResponse, response.getBody());

	        verify(tripService).createTrip(
	                "testuser@example.com",
	                request);
	    }
	    
	    @Test
	    void shouldGetMyTripsSuccessfully() {
	        // Arrange
	        Jwt jwt = Jwt.withTokenValue("test-token")
	                .header("alg", "HS256")
	                .subject("testuser@example.com")
	                .build();

	        TripResponse trip1 = new TripResponse();
	        TripResponse trip2 = new TripResponse();

	        List<TripResponse> expectedTrips = List.of(trip1, trip2);

	        when(tripService.getMyTrips("testuser@example.com"))
	                .thenReturn(expectedTrips);

	        // Act
	        ResponseEntity<List<TripResponse>> response =
	                tripController.getMyTrips(jwt);

	        // Assert
	        assertEquals(HttpStatus.OK, response.getStatusCode());
	        assertEquals(expectedTrips, response.getBody());
	        assertEquals(2, response.getBody().size());

	        verify(tripService).getMyTrips("testuser@example.com");
	    }
	    
	    @Test
	    void shouldGetTripByIdSuccessfully() {
	        // Arrange
	        Jwt jwt = Jwt.withTokenValue("test-token")
	                .header("alg", "HS256")
	                .subject("testuser@example.com")
	                .build();

	        Long tripId = 1L;

	        TripResponse expectedResponse = new TripResponse();

	        when(tripService.getTripById("testuser@example.com", tripId))
	                .thenReturn(expectedResponse);

	        // Act
	        ResponseEntity<TripResponse> response =
	                tripController.getTripById(jwt, tripId);

	        // Assert
	        assertEquals(HttpStatus.OK, response.getStatusCode());
	        assertEquals(expectedResponse, response.getBody());

	        verify(tripService).getTripById("testuser@example.com", tripId);
	    }
	    
	    @Test
	    void shouldUpdateTripSuccessfully() {
	        // Arrange
	        Jwt jwt = Jwt.withTokenValue("test-token")
	                .header("alg", "HS256")
	                .subject("testuser@example.com")
	                .build();

	        Long tripId = 1L;

	        CreateTripRequest request = new CreateTripRequest();

	        TripResponse expectedResponse = new TripResponse();

	        when(tripService.updateTrip(
	                eq("testuser@example.com"),
	                eq(tripId),
	                any(CreateTripRequest.class)))
	                .thenReturn(expectedResponse);

	        // Act
	        ResponseEntity<TripResponse> response =
	                tripController.updateTrip(jwt, tripId, request);

	        // Assert
	        assertEquals(HttpStatus.OK, response.getStatusCode());
	        assertEquals(expectedResponse, response.getBody());

	        verify(tripService).updateTrip(
	                "testuser@example.com",
	                tripId,
	                request);
	    }
	    
	    @Test
	    void shouldDeleteTripSuccessfully() {
	        // Arrange
	        Jwt jwt = Jwt.withTokenValue("test-token")
	                .header("alg", "HS256")
	                .subject("testuser@example.com")
	                .build();

	        Long tripId = 1L;

	        // Act
	        ResponseEntity<Void> response =
	                tripController.deleteTrip(jwt, tripId);

	        // Assert
	        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
	        assertEquals(null, response.getBody());

	        verify(tripService).deleteTrip("testuser@example.com", tripId);
	    }
	    
	    @Test
	    void shouldReturnEmptyListWhenUserHasNoTrips() {
	        // Arrange
	        Jwt jwt = Jwt.withTokenValue("test-token")
	                .header("alg", "HS256")
	                .subject("newuser@example.com")
	                .build();

	        when(tripService.getMyTrips("newuser@example.com"))
	                .thenReturn(List.of());

	        // Act
	        ResponseEntity<List<TripResponse>> response =
	                tripController.getMyTrips(jwt);

	        // Assert
	        assertEquals(HttpStatus.OK, response.getStatusCode());
	        assertNotNull(response.getBody());
	        assertTrue(response.getBody().isEmpty());

	        verify(tripService).getMyTrips("newuser@example.com");
	    }
}
