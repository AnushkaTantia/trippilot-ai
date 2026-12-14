package com.trippilot.integration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TripIntegrationTest {
	
	@Autowired
	private MockMvc mockMvc;

    @Container
    static final MySQLContainer<?> mysql =
            new MySQLContainer<>("mysql:8.4")
                    .withDatabaseName("trippilot_test")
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
    void contextLoads() {
        // Verifies that the Spring application context starts successfully.
    }
    
    @Test
    void shouldRegisterUserCreateTripAndRetrieveIt() throws Exception {

        String email = "integrationtest@example.com";

        // 1. Register a real user in MySQL
        String registerRequest = """
                {
                    "email": "integrationtest@example.com",
                    "password": "TestPassword123!",
                    "firstName": "Integration",
                    "lastName": "Tester"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerRequest))
                .andExpect(status().isCreated());

        // 2. Create a trip using authenticated test JWT
        String tripRequest = """
                {
                    "title": "Integration Test Vacation",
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

        mockMvc.perform(post("/api/trips")
                .with(jwt().jwt(jwt -> jwt.subject(email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(tripRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title")
                        .value("Integration Test Vacation"))
                .andExpect(jsonPath("$.destination")
                        .value("Manali"));

        // 3. Retrieve trips from the actual database
        mockMvc.perform(get("/api/trips")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title")
                        .value("Integration Test Vacation"))
                .andExpect(jsonPath("$[0].destination")
                        .value("Manali"));
        
        String updateRequest = """
                {
                    "title": "Updated Integration Vacation",
                    "destination": "Shimla",
                    "country": "India",
                    "origin": "Raipur",
                    "startDate": "2027-01-10",
                    "endDate": "2027-01-15",
                    "travelerCount": 3,
                    "estimatedBudget": 55000,
                    "currency": "INR",
                    "travelStyle": "ADVENTURE"
                }
                """;
        
        mockMvc.perform(put("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(email)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title")
                        .value("Updated Integration Vacation"))
                .andExpect(jsonPath("$.destination")
                        .value("Shimla"));
        
        mockMvc.perform(get("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destination").value("Shimla"))
                .andExpect(jsonPath("$.estimatedBudget").value(55000));
        
        String secondUserEmail = "integrationuser2@example.com";

        String secondUserRequest = """
                {
                    "email": "integrationuser2@example.com",
                    "password": "TestPassword123!",
                    "firstName": "Second",
                    "lastName": "User"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(secondUserRequest))
                .andExpect(status().isCreated());
        
        mockMvc.perform(get("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(secondUserEmail))))
                .andExpect(status().isNotFound());
        
        mockMvc.perform(put("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(secondUserEmail)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateRequest))
                .andExpect(status().isNotFound());
        
        mockMvc.perform(delete("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(secondUserEmail))))
                .andExpect(status().isNotFound());
        
        mockMvc.perform(get("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destination").value("Shimla"));
        
        mockMvc.perform(delete("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isNoContent());
        
        mockMvc.perform(get("/api/trips/1")
                .with(jwt().jwt(jwt -> jwt.subject(email))))
                .andExpect(status().isNotFound());
    }
    
    @Test
    void shouldLoginAndAccessProtectedEndpointUsingRealJwt() throws Exception {

        String email = "jwtintegration@example.com";
        String password = "JwtTestPassword123!";

        // 1. Register user
        String registerRequest = """
                {
                    "email": "jwtintegration@example.com",
                    "password": "JwtTestPassword123!",
                    "firstName": "JWT",
                    "lastName": "Tester"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerRequest))
                .andExpect(status().isCreated());

        // 2. Login using actual credentials
        String loginRequest = """
                {
                    "email": "jwtintegration@example.com",
                    "password": "JwtTestPassword123!"
                }
                """;

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginRequest))
                .andExpect(status().isOk())
                .andReturn();

        // 3. Extract the actual JWT from LoginResponse
        String responseBody =
                loginResult.getResponse().getContentAsString();

        String accessToken =
                JsonPath.read(responseBody, "$.accessToken");

        String tokenType =
                JsonPath.read(responseBody, "$.tokenType");

        // 4. Verify token response
        org.junit.jupiter.api.Assertions.assertNotNull(accessToken);
        org.junit.jupiter.api.Assertions.assertFalse(accessToken.isBlank());
        org.junit.jupiter.api.Assertions.assertEquals("Bearer", tokenType);

        // 5. Access protected endpoint using the real JWT
        mockMvc.perform(get("/api/trips")
                .header(HttpHeaders.AUTHORIZATION,
                        tokenType + " " + accessToken))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
    
    @Test
    void shouldRejectLoginWithIncorrectPassword() throws Exception {

        // Arrange: Register a user
        String registerRequest = """
                {
                    "email": "wrongpassword@example.com",
                    "password": "CorrectPassword123!",
                    "firstName": "Test",
                    "lastName": "User"
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerRequest))
                .andExpect(status().isCreated());

        // Act: Attempt login with incorrect password
        String loginRequest = """
                {
                    "email": "wrongpassword@example.com",
                    "password": "WrongPassword123!"
                }
                """;

        // Assert
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginRequest))
                .andExpect(status().isUnauthorized());
    }
    
    @Test
    void shouldRejectRequestWithInvalidJwt() throws Exception {
        mockMvc.perform(get("/api/trips")
                .header("Authorization", "Bearer invalid.jwt.token"))
            .andExpect(status().isUnauthorized());
    }
    
}