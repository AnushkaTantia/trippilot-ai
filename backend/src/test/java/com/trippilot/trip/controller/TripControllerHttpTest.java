package com.trippilot.trip.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.trippilot.monitoring.Traffic;
import com.trippilot.trip.service.TripService;
import static org.mockito.Mockito.when;

import java.util.List;

import com.trippilot.trip.dto.TripResponse;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import org.springframework.beans.factory.annotation.Autowired;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import com.trippilot.trip.dto.CreateTripRequest;
import static org.mockito.Mockito.verifyNoInteractions;
import com.trippilot.common.exception.TripNotFoundException;

// Requests are counted in the database, which is not there in this test.
@WebMvcTest(controllers = TripController.class,
        excludeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = Traffic.class))
class TripControllerHttpTest {
		
	@Autowired
	private MockMvc mockMvc;
	@MockitoBean
    private TripService tripService;
	
	@Test
	void shouldGetMyTripsThroughHttpSuccessfully() throws Exception {
	    // Arrange
	    when(tripService.getMyTrips("testuser@example.com"))
	            .thenReturn(List.of());

	    // Act & Assert
	    mockMvc.perform(get("/api/v1/trips")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com"))))
	            .andExpect(status().isOk())
	            .andExpect(content().json("[]"));
	}
	
	@Test
	void shouldCreateTripThroughHttpSuccessfully() throws Exception {
	    // Arrange
	    TripResponse expectedResponse = new TripResponse();
	    expectedResponse.setId(1L);
	    expectedResponse.setTitle("Winter Vacation");
	    expectedResponse.setDestination("Manali");
	    expectedResponse.setCountry("India");

	    when(tripService.createTrip(
	            eq("testuser@example.com"),
	            any(CreateTripRequest.class)))
	            .thenReturn(expectedResponse);

	    String requestJson = """
	            {
	                "title": "Winter Vacation",
	                "destination": "Manali",
	                "country": "India",
	                "origin": "Jamshedpur",
	                "startDate": "2026-12-20",
	                "endDate": "2026-12-25",
	                "travelerCount": 2,
	                "estimatedBudget": 45000,
	                "currency": "INR",
	                "travelStyle": "ADVENTURE",
	                "planningRequirements": {
	                    "notes": "Scenic places and moderate activities"
	                }
	            }
	            """;

	    // Act & Assert
	    mockMvc.perform(post("/api/v1/trips")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com")))
	            .contentType(MediaType.APPLICATION_JSON)
	            .content(requestJson))
	            .andExpect(status().isCreated())
	            .andExpect(jsonPath("$.id").value(1))
	            .andExpect(jsonPath("$.title").value("Winter Vacation"))
	            .andExpect(jsonPath("$.destination").value("Manali"))
	            .andExpect(jsonPath("$.country").value("India"));

	    verify(tripService).createTrip(
	            eq("testuser@example.com"),
	            any(CreateTripRequest.class));
	}
	
	@Test
	void shouldRejectTripCreationWithBlankTitle() throws Exception {
	    // Arrange
	    String invalidRequestJson = """
	            {
	                "title": "",
	                "destination": "Manali",
	                "country": "India",
	                "origin": "Jamshedpur",
	                "startDate": "2026-12-20",
	                "endDate": "2026-12-25",
	                "travelerCount": 2,
	                "estimatedBudget": 45000,
	                "currency": "INR",
	                "travelStyle": "ADVENTURE"
	            }
	            """;

	    // Act & Assert
	    mockMvc.perform(post("/api/v1/trips")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com")))
	            .contentType(MediaType.APPLICATION_JSON)
	            .content(invalidRequestJson))
	            .andExpect(status().isBadRequest());

	    // Validation should prevent the service from being called
	    verifyNoInteractions(tripService);
	}
	
	@Test
	void shouldRejectTripCreationWithZeroTravelers() throws Exception {
	    // Arrange
	    String invalidRequestJson = """
	            {
	                "title": "Winter Vacation",
	                "destination": "Manali",
	                "country": "India",
	                "origin": "Jamshedpur",
	                "startDate": "2026-12-20",
	                "endDate": "2026-12-25",
	                "travelerCount": 0,
	                "estimatedBudget": 45000,
	                "currency": "INR",
	                "travelStyle": "ADVENTURE"
	            }
	            """;

	    // Act & Assert
	    mockMvc.perform(post("/api/v1/trips")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com")))
	            .contentType(MediaType.APPLICATION_JSON)
	            .content(invalidRequestJson))
	            .andExpect(status().isBadRequest());

	    // Validation must prevent service execution
	    verifyNoInteractions(tripService);
	}
	
	
	@Test
	void shouldRejectTripCreationWithNegativeBudget() throws Exception {
	    // Arrange
	    String invalidRequestJson = """
	            {
	                "title": "Winter Vacation",
	                "destination": "Manali",
	                "country": "India",
	                "origin": "Jamshedpur",
	                "startDate": "2026-12-20",
	                "endDate": "2026-12-25",
	                "travelerCount": 2,
	                "estimatedBudget": -1000,
	                "currency": "INR",
	                "travelStyle": "ADVENTURE"
	            }
	            """;

	    // Act & Assert
	    mockMvc.perform(post("/api/v1/trips")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com")))
	            .contentType(MediaType.APPLICATION_JSON)
	            .content(invalidRequestJson))
	            .andExpect(status().isBadRequest());

	    // Validation should prevent service execution
	    verifyNoInteractions(tripService);
	}
	
	@Test
	void shouldGetTripByIdThroughHttpSuccessfully() throws Exception {
	    // Arrange
	    TripResponse trip = new TripResponse();
	    trip.setId(1L);
	    trip.setTitle("Winter Vacation");
	    trip.setDestination("Manali");
	    trip.setCountry("India");

	    when(tripService.getTripById("testuser@example.com", 1L))
	            .thenReturn(trip);

	    // Act & Assert
	    mockMvc.perform(get("/api/v1/trips/1")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com"))))
	            .andExpect(status().isOk())
	            .andExpect(jsonPath("$.id").value(1))
	            .andExpect(jsonPath("$.title").value("Winter Vacation"))
	            .andExpect(jsonPath("$.destination").value("Manali"))
	            .andExpect(jsonPath("$.country").value("India"));

	    verify(tripService).getTripById("testuser@example.com", 1L);
	}
	
	@Test
	void shouldUpdateTripThroughHttpSuccessfully() throws Exception {
	    // Arrange
	    TripResponse updatedTrip = new TripResponse();
	    updatedTrip.setId(1L);
	    updatedTrip.setTitle("Winter Vacation Updated");
	    updatedTrip.setDestination("Shimla");
	    updatedTrip.setCountry("India");

	    String requestJson = """
	            {
	                "title": "Winter Vacation Updated",
	                "destination": "Shimla",
	                "country": "India",
	                "origin": "Jamshedpur",
	                "startDate": "2026-12-20",
	                "endDate": "2026-12-25",
	                "travelerCount": 3,
	                "estimatedBudget": 60000,
	                "currency": "INR",
	                "travelStyle": "ADVENTURE"
	            }
	            """;

	    when(tripService.updateTrip(
	            eq("testuser@example.com"),
	            eq(1L),
	            any(CreateTripRequest.class)))
	            .thenReturn(updatedTrip);

	    // Act & Assert
	    mockMvc.perform(put("/api/v1/trips/1")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com")))
	            .contentType(MediaType.APPLICATION_JSON)
	            .content(requestJson))
	            .andExpect(status().isOk())
	            .andExpect(jsonPath("$.id").value(1))
	            .andExpect(jsonPath("$.title")
	                    .value("Winter Vacation Updated"))
	            .andExpect(jsonPath("$.destination").value("Shimla"))
	            .andExpect(jsonPath("$.country").value("India"));

	    verify(tripService).updateTrip(
	            eq("testuser@example.com"),
	            eq(1L),
	            any(CreateTripRequest.class));
	}
	
	@Test
	void shouldRejectTripUpdateWithZeroTravelers() throws Exception {
	    // Arrange
	    String invalidRequestJson = """
	            {
	                "title": "Winter Vacation",
	                "destination": "Manali",
	                "country": "India",
	                "origin": "Jamshedpur",
	                "startDate": "2026-12-20",
	                "endDate": "2026-12-25",
	                "travelerCount": 0,
	                "estimatedBudget": 45000,
	                "currency": "INR",
	                "travelStyle": "ADVENTURE"
	            }
	            """;

	    // Act & Assert
	    mockMvc.perform(put("/api/v1/trips/1")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com")))
	            .contentType(MediaType.APPLICATION_JSON)
	            .content(invalidRequestJson))
	            .andExpect(status().isBadRequest());

	    verifyNoInteractions(tripService);
	}
	
	@Test
	void shouldDeleteTripThroughHttpSuccessfully() throws Exception {
	    // Act & Assert
	    mockMvc.perform(delete("/api/v1/trips/1")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com"))))
	            .andExpect(status().isNoContent());

	    verify(tripService).deleteTrip("testuser@example.com", 1L);
	}
	
	@Test
	void shouldRejectGetTripsWithoutAuthentication() throws Exception {
	    // Act & Assert
	    mockMvc.perform(get("/api/v1/trips"))
	            .andExpect(status().isUnauthorized());

	    // The service must not be called
	    verifyNoInteractions(tripService);
	}
	
	@Test
	void shouldReturnNotFoundWhenTripDoesNotExist() throws Exception {
	    // Arrange
	    when(tripService.getTripById("testuser@example.com", 999L))
	            .thenThrow(new TripNotFoundException("Trip not found"));

	    // Act & Assert
	    mockMvc.perform(get("/api/v1/trips/999")
	            .with(jwt().jwt(jwt -> jwt
	                    .subject("testuser@example.com"))))
	            .andExpect(status().isNotFound());

	    verify(tripService).getTripById("testuser@example.com", 999L);
	}
}