package com.trippilot.simulator;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.simulator.BookingService.Booking;
import com.trippilot.simulator.ScenarioService.Scenario;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Backs the control panel page. */
@RestController
@RequestMapping("/admin")
class AdminController {

    record ScenarioChange(boolean enabled) { }

    record DelayRequest(@Min(1) @Max(1440) int minutes) { }

    private final ScenarioService scenarios;
    private final BookingService bookings;
    private final WebhookSender webhooks;

    AdminController(ScenarioService scenarios, BookingService bookings, WebhookSender webhooks) {
        this.scenarios = scenarios;
        this.bookings = bookings;
        this.webhooks = webhooks;
    }

    @GetMapping("/scenarios")
    List<Scenario> scenarios() {
        return scenarios.all();
    }

    @PutMapping("/scenarios/{name}")
    List<Scenario> setScenario(@PathVariable String name, @RequestBody ScenarioChange change) {
        scenarios.set(name, change.enabled());
        return scenarios.all();
    }

    @GetMapping("/bookings")
    List<Booking> bookings() {
        return bookings.recent();
    }

    @PostMapping("/bookings/{reference}/delay")
    @ResponseStatus(HttpStatus.ACCEPTED)
    void delay(@PathVariable String reference, @Valid @RequestBody DelayRequest request) {
        Booking booking = bookings.get(reference);
        webhooks.send(Map.of(
                "eventId", UUID.randomUUID().toString(),
                "type", "DELAYED",
                "bookingReference", booking.reference(),
                "delayMinutes", request.minutes()));
    }
}
