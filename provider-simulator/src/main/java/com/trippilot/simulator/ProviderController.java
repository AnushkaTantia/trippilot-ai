package com.trippilot.simulator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.simulator.BookingService.Booking;
import com.trippilot.simulator.OfferSearchService.Place;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** The API a real travel provider would offer. */
@RestController
@RequestMapping("/v1")
class ProviderController {

    record HotelSearch(@NotEmpty @Size(max = 30) List<Place> hotels, @NotNull LocalDate checkIn,
            @NotNull LocalDate checkOut, @Min(1) @Max(20) int travelers, @Min(1) @Max(20) Integer rooms) { }

    record CabSearch(@Positive double distanceKm, @Min(1) @Max(20) int passengers,
            @NotNull LocalDateTime pickup) { }

    record TableSearch(@NotEmpty @Size(max = 30) List<Place> restaurants,
            @NotNull LocalDateTime time, @Min(1) @Max(20) int partySize) { }

    record Reschedule(@NotNull LocalDateTime startsAt) { }

    record BookingRequest(@NotBlank String offerId) { }

    private final OfferSearchService search;
    private final BookingService bookings;
    private final ScenarioService scenarios;

    ProviderController(OfferSearchService search, BookingService bookings, ScenarioService scenarios) {
        this.search = search;
        this.bookings = bookings;
        this.scenarios = scenarios;
    }

    @GetMapping("/flights")
    List<Offer> flights(@RequestParam double fromLat, @RequestParam double fromLon,
            @RequestParam double toLat, @RequestParam double toLon,
            @RequestParam LocalDate date, @RequestParam @Min(1) @Max(20) int travelers,
            @RequestParam(defaultValue = "") List<@Min(0) @Max(17) Integer> childAges) {
        scenarios.beforeProviderCall();
        return search.flights(fromLat, fromLon, toLat, toLon, date, travelers, childAges);
    }

    @GetMapping("/trains")
    List<Offer> trains(@RequestParam double fromLat, @RequestParam double fromLon,
            @RequestParam double toLat, @RequestParam double toLon,
            @RequestParam LocalDate date, @RequestParam @Min(1) @Max(20) int travelers,
            @RequestParam(defaultValue = "") List<@Min(0) @Max(17) Integer> childAges) {
        scenarios.beforeProviderCall();
        return search.trains(fromLat, fromLon, toLat, toLon, date, travelers, childAges);
    }

    @GetMapping("/buses")
    List<Offer> buses(@RequestParam double fromLat, @RequestParam double fromLon,
            @RequestParam double toLat, @RequestParam double toLon,
            @RequestParam LocalDate date, @RequestParam @Min(1) @Max(20) int travelers) {
        scenarios.beforeProviderCall();
        return search.buses(fromLat, fromLon, toLat, toLon, date, travelers);
    }

    @PostMapping("/hotels/search")
    List<Offer> hotels(@Valid @RequestBody HotelSearch request) {
        scenarios.beforeProviderCall();
        return search.hotels(request.hotels(), request.checkIn(), request.checkOut(),
                request.rooms() == null ? (request.travelers() + 1) / 2 : request.rooms());
    }

    @PostMapping("/cabs/search")
    List<Offer> cabs(@Valid @RequestBody CabSearch request) {
        scenarios.beforeProviderCall();
        return search.cabs(request.distanceKm(), request.passengers(), request.pickup());
    }

    @PostMapping("/restaurants/search")
    List<Offer> tables(@Valid @RequestBody TableSearch request) {
        scenarios.beforeProviderCall();
        return search.tables(request.restaurants(), request.time(), request.partySize());
    }

    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    Booking book(@RequestHeader("Idempotency-Key") String key, @Valid @RequestBody BookingRequest request) {
        scenarios.beforeProviderCall();
        return bookings.book(request.offerId(), key);
    }

    @GetMapping("/bookings/{reference}")
    Booking get(@PathVariable String reference) {
        scenarios.beforeProviderCall();
        return bookings.get(reference);
    }

    @PostMapping("/bookings/cancel-by-key")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancelByKey(@RequestHeader("Idempotency-Key") String key) {
        scenarios.beforeProviderCall();
        bookings.cancelByKey(key);
    }

    @PostMapping("/bookings/{reference}/reschedule")
    Booking reschedule(@PathVariable String reference, @Valid @RequestBody Reschedule request) {
        scenarios.beforeProviderCall();
        return bookings.reschedule(reference, request.startsAt());
    }

    @PostMapping("/bookings/{reference}/cancel")
    Booking cancel(@PathVariable String reference) {
        scenarios.beforeProviderCall();
        return bookings.cancel(reference);
    }
}
