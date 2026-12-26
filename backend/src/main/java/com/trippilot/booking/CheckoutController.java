package com.trippilot.booking;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.booking.CheckoutService.BookingOverview;
import com.trippilot.booking.CheckoutService.CheckoutView;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1")
class CheckoutController {

    record PaymentConfirmation(@NotBlank @Size(max = 100) String paymentId, @Size(max = 200) String signature) { }

    private final CheckoutService checkouts;

    CheckoutController(CheckoutService checkouts) {
        this.checkouts = checkouts;
    }

    @GetMapping("/trips/{tripId}/booking")
    BookingOverview overview(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return checkouts.overview(jwt.getSubject(), tripId);
    }

    @PostMapping("/trips/{tripId}/checkouts")
    @ResponseStatus(HttpStatus.CREATED)
    CheckoutView start(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String key) {
        return checkouts.start(jwt.getSubject(), tripId, key);
    }

    @PostMapping("/checkouts/{id}/payment")
    CheckoutView confirmPayment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody PaymentConfirmation request) {
        return checkouts.confirmPayment(jwt.getSubject(), id, request.paymentId(), request.signature());
    }

    @PostMapping("/checkouts/{id}/cancel")
    CheckoutView cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return checkouts.cancel(jwt.getSubject(), id);
    }
}
