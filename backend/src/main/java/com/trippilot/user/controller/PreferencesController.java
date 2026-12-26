package com.trippilot.user.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.user.dto.PreferencesDto;
import com.trippilot.user.service.PreferencesService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/users/me/preferences")
class PreferencesController {

    private final PreferencesService preferences;

    PreferencesController(PreferencesService preferences) {
        this.preferences = preferences;
    }

    @GetMapping
    PreferencesDto get(@AuthenticationPrincipal Jwt jwt) {
        return preferences.get(jwt.getSubject());
    }

    @PutMapping
    PreferencesDto update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PreferencesDto request) {
        return preferences.update(jwt.getSubject(), request);
    }
}
