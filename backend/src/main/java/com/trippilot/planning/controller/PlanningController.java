package com.trippilot.planning.controller;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.trippilot.ai.PlannerEvent;
import com.trippilot.planning.plan.PlanRequest;
import com.trippilot.planning.service.PlanningService;
import com.trippilot.planning.service.PlanningService.SessionSummary;
import com.trippilot.planning.service.PlanningService.SessionView;

import jakarta.annotation.PreDestroy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/v1/planning")
class PlanningController {

    record MessageRequest(@NotBlank @Size(max = 2000) String content) { }

    private static final long STREAM_TIMEOUT_MILLIS = 180_000;

    private final PlanningService planning;
    private final ExecutorService replies = Executors.newVirtualThreadPerTaskExecutor();

    PlanningController(PlanningService planning) {
        this.planning = planning;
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

    @PostMapping("/plans")
    @ResponseStatus(HttpStatus.CREATED)
    SessionView planFromForm(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PlanRequest request) {
        return planning.planFromForm(jwt.getSubject(), request);
    }

    /** Streams progress, plans and the reply as server-sent events. */
    @PostMapping(path = "/sessions/{id}/messages", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter send(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody MessageRequest request) {
        SseEmitter stream = new SseEmitter(STREAM_TIMEOUT_MILLIS);
        Runnable reply = planning.prepareReply(jwt.getSubject(), id, request.content(),
                event -> send(stream, event));
        replies.execute(() -> {
            reply.run();
            stream.complete();
        });
        return stream;
    }

    /** If the browser has gone, the reply is still finished and saved. */
    private static void send(SseEmitter stream, PlannerEvent event) {
        try {
            stream.send(SseEmitter.event()
                    .name(event.type().name().toLowerCase(Locale.ROOT))
                    .data(event.data(), MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException ignored) {
            // Nobody is listening any more.
        }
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

    @PreDestroy
    void stop() {
        replies.shutdown();
    }
}
