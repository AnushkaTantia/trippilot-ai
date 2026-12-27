package com.trippilot.planning.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.planning.plan.PlanRequest;
import com.trippilot.planning.service.GuestPlanService;
import com.trippilot.planning.service.GuestPlanService.GuestPlanView;
import com.trippilot.planning.service.PlanningService.SessionView;

import jakarta.validation.Valid;

/** Planning without an account. Only taking a plan into an account needs a login. */
@RestController
@RequestMapping("/api/v1/planning/guest-plans")
class GuestPlanController {

    private final GuestPlanService plans;

    GuestPlanController(GuestPlanService plans) {
        this.plans = plans;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    GuestPlanView create(@Valid @RequestBody PlanRequest request) {
        return plans.create(request);
    }

    @GetMapping("/{key}")
    GuestPlanView get(@PathVariable String key) {
        return plans.get(key);
    }

    @PostMapping("/{key}/claim")
    SessionView claim(@AuthenticationPrincipal Jwt jwt, @PathVariable String key) {
        return plans.claim(jwt.getSubject(), key);
    }
}
