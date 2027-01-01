package com.trippilot.booking;

import java.math.BigDecimal;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.booking.OwnBookingService.BookingList;
import com.trippilot.booking.OwnBookingService.TicketStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/own-bookings")
class OwnBookingController {

    /** Everything is optional: ticking something off is enough. */
    record OwnBookingRequest(@Size(max = 50) String reference,
            @DecimalMin("0.01") @DecimalMax("10000000") @Digits(integer = 10, fraction = 2) BigDecimal amount,
            TicketStatus ticketStatus) { }

    record Cancellation(@NotNull @DecimalMin("0") @DecimalMax("10000000") @Digits(integer = 10, fraction = 2)
            BigDecimal refund) { }

    private final OwnBookingService bookings;

    OwnBookingController(OwnBookingService bookings) {
        this.bookings = bookings;
    }

    @GetMapping
    BookingList list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return bookings.list(jwt.getSubject(), tripId);
    }

    @PutMapping("/offers/{offerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long offerId,
            @Valid @RequestBody OwnBookingRequest request) {
        bookings.save(jwt.getSubject(), tripId, offerId, request.reference(), request.amount(),
                request.ticketStatus());
    }

    @PostMapping("/{bookingId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long bookingId,
            @Valid @RequestBody Cancellation request) {
        bookings.cancel(jwt.getSubject(), tripId, bookingId, request.refund());
    }

    @DeleteMapping("/{bookingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId, @PathVariable Long bookingId) {
        bookings.remove(jwt.getSubject(), tripId, bookingId);
    }
}
