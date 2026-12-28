package com.trippilot.planning.controller;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.planning.plan.Choices;
import com.trippilot.planning.plan.PlanRequest;
import com.trippilot.planning.plan.TripOptions;
import com.trippilot.planning.plan.TripPlaces;
import com.trippilot.planning.service.PlanningService;
import com.trippilot.planning.service.PlanningService.SessionSummary;
import com.trippilot.planning.service.PlanningService.SessionView;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/planning")
class PlanningController {

    record MessageRequest(@NotBlank @Size(max = 2000) String content) { }

    private final PlanningService planning;
    private final EventStreams streams;

    PlanningController(PlanningService planning, EventStreams streams) {
        this.planning = planning;
        this.streams = streams;
    }

    @GetMapping("/status")
    Map<String, Boolean> status() {
        return Map.of("aiEnabled", planning.aiEnabled());
    }

    @GetMapping("/sessions")
    List<SessionSummary> list(@AuthenticationPrincipal Jwt jwt) {
        return planning.list(jwt.getSubject());
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    SessionSummary start(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MessageRequest request) {
        return planning.start(jwt.getSubject(), request.content());
    }

    @GetMapping("/sessions/{id}")
    SessionView get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return planning.get(jwt.getSubject(), id);
    }

    @GetMapping("/sessions/{id}/options")
    TripOptions options(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return planning.options(jwt.getSubject(), id);
    }

    @GetMapping("/sessions/{id}/places")
    TripPlaces places(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return planning.places(jwt.getSubject(), id);
    }

    @PutMapping("/sessions/{id}/choices")
    SessionView choose(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody Choices choices) {
        return planning.choose(jwt.getSubject(), id, choices);
    }

    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.CREATED)
    SessionView planFromForm(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlanRequest request) {
        return planning.planFromForm(jwt.getSubject(), request, step -> { });
    }

    /** The same for browsers, which show the steps while people wait. */
    @PostMapping(path = "/plans", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    EventStream planWithProgress(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlanRequest request) {
        String email = jwt.getSubject();
        return streams.plan(progress -> planning.planFromForm(email, request, progress));
    }

    /** Streams progress, plans and the reply as server-sent events. */
    @PostMapping(path = "/sessions/{id}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    EventStream send(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody MessageRequest request) {
        EventStream stream = new EventStream();
        streams.run(stream, planning.prepareReply(jwt.getSubject(), id, request.content(),
                event -> stream.tell(event.type().name().toLowerCase(Locale.ROOT), event.data())));
        return stream;
    }

    @PostMapping("/sessions/{id}/approve")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return Map.of("tripId", planning.approve(jwt.getSubject(), id));
    }

    @PostMapping("/trips/{tripId}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    SessionView changeTrip(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        return planning.changeSession(jwt.getSubject(), tripId);
    }

    @PostMapping("/trips/{tripId}/refresh-prices")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void refreshPrices(@AuthenticationPrincipal Jwt jwt, @PathVariable Long tripId) {
        planning.refreshPrices(jwt.getSubject(), tripId);
    }
}
