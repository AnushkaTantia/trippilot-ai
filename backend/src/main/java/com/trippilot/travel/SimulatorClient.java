package com.trippilot.travel;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.places.Place;
import com.trippilot.places.Point;

/** HTTP client for the provider simulator. A real provider would get a client just like this. */
@Component
class SimulatorClient {

    record PlaceRef(String id, String name, Double stars) { }

    record Booking(String reference, String status) { }

    private static final String NAME = "Travel provider";
    private static final ParameterizedTypeReference<List<Offer>> OFFERS =
            new ParameterizedTypeReference<>() { };

    private final RestClient client;
    private final ProviderCalls calls;

    SimulatorClient(ProviderCalls calls,
            @Value("${simulator.base-url}") String baseUrl,
            @Value("${simulator.api-key}") String apiKey) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                        .connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader("X-Api-Key", apiKey).build();
        this.calls = calls;
    }

    List<Offer> flights(Point from, Point to, LocalDate date, Party party) {
        return journeys("flights", from, to, date, party);
    }

    List<Offer> trains(Point from, Point to, LocalDate date, Party party) {
        return journeys("trains", from, to, date, party);
    }

    List<Offer> buses(Point from, Point to, LocalDate date, Party party) {
        return journeys("buses", from, to, date, party);
    }

    private List<Offer> journeys(String kind, Point from, Point to, LocalDate date, Party party) {
        return call(() -> client.get()
                .uri("/v1/{kind}?fromLat={a}&fromLon={b}&toLat={c}&toLon={d}&date={date}&travelers={n}"
                                + "&childAges={ages}",
                        kind, from.latitude(), from.longitude(), to.latitude(), to.longitude(), date, party.travelers(),
                        party.childAges().stream().map(String::valueOf).collect(Collectors.joining(",")))
                .retrieve().body(OFFERS));
    }

    List<Offer> hotels(List<Place> hotels, LocalDate checkIn, LocalDate checkOut, Party party) {
        return search("hotels", Map.of("hotels", refs(hotels),
                "checkIn", checkIn, "checkOut", checkOut,
                "travelers", party.travelers(), "rooms", party.rooms()));
    }

    List<Offer> cabs(double distanceKm, int passengers, LocalDateTime pickup) {
        return search("cabs", Map.of(
                "distanceKm", distanceKm, "passengers", passengers, "pickup", pickup));
    }

    List<Offer> tables(List<Place> restaurants, LocalDateTime time, int partySize) {
        return search("restaurants", Map.of(
                "restaurants", refs(restaurants), "time", time, "partySize", partySize));
    }

    private List<Offer> search(String kind, Map<String, Object> body) {
        return call(() -> client.post().uri("/v1/{kind}/search", kind).body(body)
                .retrieve().body(OFFERS));
    }

    private static List<PlaceRef> refs(List<Place> places) {
        return places.stream().map(place -> new PlaceRef(place.id(), place.name(),
                place.hotel() == null ? null : place.hotel().stars())).toList();
    }

    String book(String offerId, String idempotencyKey) {
        return call(() -> client.post().uri("/v1/bookings")
                .header("Idempotency-Key", idempotencyKey)
                .body(Map.of("offerId", offerId))
                .retrieve().body(Booking.class)).reference();
    }

    void cancel(String idempotencyKey) {
        call(() -> client.post().uri("/v1/bookings/cancel-by-key")
                .header("Idempotency-Key", idempotencyKey)
                .retrieve().toBodilessEntity());
    }

    void reschedule(String reference, LocalDateTime startsAt) {
        call(() -> client.post().uri("/v1/bookings/{reference}/reschedule", reference)
                .body(Map.of("startsAt", startsAt))
                .retrieve().body(Booking.class));
    }

    private <T> T call(Supplier<T> request) {
        try {
            T result = calls.call(NAME, request);
            if (result == null) {
                throw new ProviderException(NAME + " returned an empty response");
            }
            return result;
        } catch (HttpClientErrorException.Conflict | HttpClientErrorException.Gone
                | HttpClientErrorException.NotFound e) {
            throw new OfferUnavailableException("This option is no longer available");
        } catch (HttpClientErrorException e) {
            throw new ProviderException(NAME + " rejected the request (" + e.getStatusCode().value() + ")", e);
        }
    }
}
