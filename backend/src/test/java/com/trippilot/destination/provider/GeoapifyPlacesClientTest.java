
package com.trippilot.destination.provider;

import com.trippilot.destination.config.GeoapifyProperties;
import com.trippilot.destination.dto.PlaceSearchResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.containsString;
import org.springframework.test.web.client.ResponseCreator;
import java.io.IOException;

import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;

class GeoapifyPlacesClientTest {

    private static final String BASE_URL = "https://api.geoapify.com";

    private static final String PLACE_ID =
            "manali-test-place-id";

    private MockRestServiceServer mockServer;
    private GeoapifyPlacesClient geoapifyPlacesClient;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE_URL);

        mockServer = MockRestServiceServer.bindTo(builder).build();

        RestClient restClient = builder.build();

        GeoapifyProperties properties =
                new GeoapifyProperties(BASE_URL, "test-api-key");

        geoapifyPlacesClient =
                new GeoapifyPlacesClient(restClient, properties);
    }


    private void expectPlacesRequest(ResponseCreator responseCreator) {

    	mockServer.expect(requestTo(containsString("/v2/places")))
            	.andExpect(method(HttpMethod.GET))
            	.andExpect(queryParam("categories", "tourism.attraction"))
            	.andExpect(queryParam("filter", "place:" + PLACE_ID))
            	.andExpect(queryParam("limit", "20"))
            	.andExpect(queryParam("apiKey", "test-api-key"))
            	.andRespond(responseCreator);
    }

    @Test
    void shouldReturnPlacesSuccessfully() {

        String response = """
                {
                    "type": "FeatureCollection",
                    "features": [
                        {
                            "type": "Feature",
                            "properties": {
                                "place_id": "place-123",
                                "name": "Manali viewpoint",
                                "city": "Manali",
                                "state": "Himachal Pradesh",
                                "country": "India",
                                "formatted": "Manali viewpoint, Manali, India",
                                "lat": 32.24767,
                                "lon": 77.1941919,
                                "distance": 695,
                                "categories": [
                                    "tourism",
                                    "tourism.attraction",
                                    "tourism.attraction.viewpoint"
                                ],
                                "datasource": {
                                    "sourcename": "openstreetmap",
                                    "attribution": "© OpenStreetMap contributors",
                                    "license": "Open Database License"
                                }
                            }
                        }
                    ]
                }
                """;

        expectPlacesRequest(
                withSuccess(response, MediaType.APPLICATION_JSON)
        );


        List<PlaceSearchResult> results =
                geoapifyPlacesClient.searchPlaces(PLACE_ID);

        assertEquals(1, results.size());

        PlaceSearchResult place = results.get(0);

        assertEquals("place-123", place.placeId());
        assertEquals("Manali viewpoint", place.name());
        assertEquals("Manali", place.city());
        assertEquals("Himachal Pradesh", place.state());
        assertEquals("India", place.country());
        assertEquals("Manali viewpoint, Manali, India",
                place.formattedAddress());
        assertEquals("32.24767", place.latitude().toString());
        assertEquals("77.1941919", place.longitude().toString());
        assertEquals(695, place.distanceMeters());
        assertEquals(3, place.categories().size());
        assertEquals("openstreetmap", place.sourceName());
        assertEquals("© OpenStreetMap contributors", place.attribution());
        assertEquals("Open Database License", place.license());

        mockServer.verify();
    }

    @Test
    void shouldHandleMissingPlaceNameAndDatasource() {

        String response = """
                {
                    "type": "FeatureCollection",
                    "features": [
                        {
                            "type": "Feature",
                            "properties": {
                                "place_id": "place-456",
                                "city": "Manali",
                                "lat": 32.2528412,
                                "lon": 77.1921933,
                                "categories": [
                                    "tourism",
                                    "tourism.attraction"
                                ]
                            }
                        }
                    ]
                }
                """;

        expectPlacesRequest(
                withSuccess(response, MediaType.APPLICATION_JSON)
        );
        

        List<PlaceSearchResult> results =
                geoapifyPlacesClient.searchPlaces(PLACE_ID);

        assertEquals(1, results.size());

        PlaceSearchResult place = results.get(0);

        assertNull(place.name());
        assertEquals("Manali", place.city());
        assertNull(place.sourceName());
        assertNull(place.attribution());
        assertNull(place.license());

        mockServer.verify();
    }

    @Test
    void shouldReturnEmptyListWhenNoPlacesAreFound() {

        String response = """
                {
                    "type": "FeatureCollection",
                    "features": []
                }
                """;

        expectPlacesRequest(
                withSuccess(response, MediaType.APPLICATION_JSON)
        );


        List<PlaceSearchResult> results =
                geoapifyPlacesClient.searchPlaces(PLACE_ID);

        assertNotNull(results);
        assertTrue(results.isEmpty());

        mockServer.verify();
    }

    @Test
    void shouldSkipMalformedFeatureEntries() {

        String response = """
                {
                    "type": "FeatureCollection",
                    "features": [
                        null,
                        {
                            "type": "Feature",
                            "properties": "invalid"
                        },
                        {
                            "type": "Feature",
                            "properties": {
                                "place_id": "valid-place",
                                "name": "Valid attraction"
                            }
                        }
                    ]
                }
                """;

        expectPlacesRequest(
                withSuccess(response, MediaType.APPLICATION_JSON)
        );


        List<PlaceSearchResult> results =
                geoapifyPlacesClient.searchPlaces(PLACE_ID);

        assertEquals(1, results.size());
        assertEquals("valid-place", results.get(0).placeId());
        assertEquals("Valid attraction", results.get(0).name());

        mockServer.verify();
    }

    @Test
    void shouldThrowExceptionWhenGeoapifyReturnsHttpError() {

    	expectPlacesRequest(
    	        withStatus(HttpStatus.BAD_REQUEST)
    	);


        assertThrows(
                GeoapifyProviderException.class,
                () -> geoapifyPlacesClient.searchPlaces(PLACE_ID)
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectBlankPlaceIdWithoutCallingGeoapify() {

        assertThrows(
                IllegalArgumentException.class,
                () -> geoapifyPlacesClient.searchPlaces(" ")
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectRequestWhenApiKeyIsMissing() {

        GeoapifyProperties properties =
                new GeoapifyProperties(BASE_URL, "");

        GeoapifyPlacesClient client =
                new GeoapifyPlacesClient(
                        RestClient.builder().baseUrl(BASE_URL).build(),
                        properties
                );

        assertThrows(
                GeoapifyProviderException.class,
                () -> client.searchPlaces(PLACE_ID)
        );

        mockServer.verify();
    }
    

    @Test
    void shouldThrowExceptionWhenGeoapifyConnectionFails() {

    	expectPlacesRequest(
    			withException(new IOException("Connection timed out"))
    			);

    	GeoapifyProviderException exception = assertThrows(
    			GeoapifyProviderException.class,
    			() -> geoapifyPlacesClient.searchPlaces(PLACE_ID)
    			);

    	assertTrue(
    			exception.getMessage().contains("Unable to connect to Geoapify")
    			);

    	mockServer.verify();
    }

}
