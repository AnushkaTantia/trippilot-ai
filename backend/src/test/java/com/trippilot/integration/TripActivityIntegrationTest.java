
package com.trippilot.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TripActivityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Container
    static final MySQLContainer<?> mysql =
            new MySQLContainer<>("mysql:8.4")
                    .withDatabaseName("trippilot_activity_test")
                    .withUsername("testuser")
                    .withPassword("testpassword");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);

        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");

        registry.add("jwt.secret",
                () -> "test-secret-key-for-trip-pilot-integration-tests-123456");
    }

    @Test
    void shouldSaveRetrieveDeleteAndProtectTripActivities() throws Exception {

        String email = "activitytest@example.com";
        String secondUserEmail = "activitytest2@example.com";

        // 1. Register both users
        registerUser(email);
        registerUser(secondUserEmail);

        // 2. Create a trip and retrieve its actual database ID
        long tripId = createTrip(email);

        // 3. Add two attractions
        String activitiesRequest = """
                {
                    "activities": [
                        {
                            "provider": "GEOAPIFY",
                            "providerPlaceId": "manali-temple-001",
                            "name": "Hadimba Devi Temple",
                            "formattedAddress": "Old Manali, Himachal Pradesh, India",
                            "city": "Manali",
                            "state": "Himachal Pradesh",
                            "country": "India",
                            "latitude": 32.2432,
                            "longitude": 77.1892,
                            "categories": ["tourism.attraction", "religion.temple"],
                            "sourceName": "Geoapify",
                            "attribution": "OpenStreetMap contributors",
                            "license": "ODbL"
                        },
                        {
                            "provider": "GEOAPIFY",
                            "providerPlaceId": "manali-nature-001",
                            "name": "Manali Nature Park",
                            "formattedAddress": "Manali, Himachal Pradesh, India",
                            "city": "Manali",
                            "state": "Himachal Pradesh",
                            "country": "India",
                            "latitude": 32.2510,
                            "longitude": 77.1870,
                            "categories": ["tourism.attraction"],
                            "sourceName": "Geoapify",
                            "attribution": "OpenStreetMap contributors",
                            "license": "ODbL"
                        }
                    ]
                }
                """;

        mockMvc.perform(post("/api/trips/" + tripId + "/activities")
                .with(jwt().jwt(jwt -> jwt.subject(email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(activitiesRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name")
                        .value("Hadimba Devi Temple"))
                .andExpect(jsonPath("$[0].sortOrder").value(0))
                .andExpect(jsonPath("$[0].categories[0]")
                        .value("tourism.attraction"))
                .andExpect(jsonPath("$[1].name")
                        .value("Manali Nature Park"))
                .andExpect(jsonPath("$[1].sortOrder").value(1));

        // 4. Submit the same attractions again.
        // Existing attractions should be skipped.
        mockMvc.perform(post("/api/trips/" + tripId + "/activities")
                .with(jwt().jwt(jwt -> jwt.subject(email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(activitiesRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // 5. Retrieve saved attractions
        mockMvc.perform(get("/api/trips/" + tripId + "/activities")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name")
                        .value("Hadimba Devi Temple"))
                .andExpect(jsonPath("$[1].name")
                        .value("Manali Nature Park"));

        // 6. Another user must not access these activities
        mockMvc.perform(get("/api/trips/" + tripId + "/activities")
                .with(jwt().jwt(jwt -> jwt.subject(secondUserEmail))))
                .andExpect(status().isNotFound());

        // 7. Another user must not delete an activity
        mockMvc.perform(delete("/api/trips/" + tripId + "/activities/1")
                .with(jwt().jwt(jwt -> jwt.subject(secondUserEmail))))
                .andExpect(status().isNotFound());

        // 8. Original owner deletes the first activity
        mockMvc.perform(delete("/api/trips/" + tripId + "/activities/1")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isNoContent());

        // 9. Only the second activity should remain
        mockMvc.perform(get("/api/trips/" + tripId + "/activities")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name")
                        .value("Manali Nature Park"));
    }

    @Test
    void shouldRejectActivityWithBlankName() throws Exception {

        String email = "invalidactivity@example.com";

        registerUser(email);
        long tripId = createTrip(email);

        String invalidRequest = """
                {
                    "activities": [
                        {
                            "provider": "GEOAPIFY",
                            "providerPlaceId": "invalid-place-001",
                            "name": " ",
                            "latitude": 32.2432,
                            "longitude": 77.1892
                        }
                    ]
                }
                """;

        mockMvc.perform(post("/api/trips/" + tripId + "/activities")
                .with(jwt().jwt(jwt -> jwt.subject(email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidRequest))
                .andExpect(status().isBadRequest());

        // Invalid data must not be persisted
        mockMvc.perform(get("/api/trips/" + tripId + "/activities")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    private void registerUser(String email) throws Exception {

        String request = """
                {
                    "email": "%s",
                    "password": "TestPassword123!",
                    "firstName": "Activity",
                    "lastName": "Tester"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isCreated());
    }

    private long createTrip(String email) throws Exception {

        String request = """
                {
                    "title": "Manali Vacation",
                    "destination": "Manali",
                    "country": "India",
                    "origin": "Raipur",
                    "startDate": "2027-01-10",
                    "endDate": "2027-01-15",
                    "travelerCount": 2,
                    "estimatedBudget": 40000,
                    "currency": "INR",
                    "travelStyle": "ADVENTURE"
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/trips")
                .with(jwt().jwt(jwt -> jwt.subject(email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
                .andExpect(status().isCreated())
                .andReturn();

        String responseBody =
                result.getResponse().getContentAsString();

        return ((Number) JsonPath.read(responseBody, "$.id"))
                .longValue();
    }
}
