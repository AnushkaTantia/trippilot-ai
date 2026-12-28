package com.trippilot.planning.controller;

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
import com.trippilot.planning.service.GuestPlanService;
import com.trippilot.planning.service.GuestPlanService.GuestPlanView;
import com.trippilot.planning.service.PlanningService.SessionView;

import jakarta.validation.Valid;

/** Planning without an account. Only taking a plan into an account needs a login. */
@RestController
@RequestMapping("/api/v1/planning/guest-plans")
class GuestPlanController {

    private final GuestPlanService plans;
    private final EventStreams streams;

    GuestPlanController(GuestPlanService plans, EventStreams streams) {
        this.plans = plans;
        this.streams = streams;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    GuestPlanView create(@Valid @RequestBody PlanRequest request) {
        return plans.create(request, step -> { });
    }

    /** The same for browsers, which show the steps while people wait. */
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    EventStream createWithProgress(@Valid @RequestBody PlanRequest request) {
        return streams.plan(progress -> plans.create(request, progress));
    }

    @GetMapping("/{key}")
    GuestPlanView get(@PathVariable String key) {
        return plans.get(key);
    }

    @GetMapping("/{key}/options")
    TripOptions options(@PathVariable String key) {
        return plans.options(key);
    }

    @GetMapping("/{key}/places")
    TripPlaces places(@PathVariable String key) {
        return plans.places(key);
    }

    @PutMapping("/{key}/choices")
    GuestPlanView choose(@PathVariable String key, @Valid @RequestBody Choices choices) {
        return plans.choose(key, choices);
    }

    @PostMapping("/{key}/claim")
    SessionView claim(@AuthenticationPrincipal Jwt jwt, @PathVariable String key) {
        return plans.claim(jwt.getSubject(), key);
    }
}
