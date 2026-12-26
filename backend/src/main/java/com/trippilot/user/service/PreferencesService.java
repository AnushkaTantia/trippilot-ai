package com.trippilot.user.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.user.dto.PreferencesDto;
import com.trippilot.user.entity.UserPreferences;
import com.trippilot.user.repository.UserPreferencesRepository;

@Service
public class PreferencesService {

    private final CurrentUser currentUser;
    private final UserPreferencesRepository preferences;

    public PreferencesService(CurrentUser currentUser, UserPreferencesRepository preferences) {
        this.currentUser = currentUser;
        this.preferences = preferences;
    }

    @Transactional(readOnly = true)
    public PreferencesDto get(String email) {
        return PreferencesDto.from(find(email));
    }

    @Transactional
    public PreferencesDto update(String email, PreferencesDto request) {
        UserPreferences saved = find(email);
        saved.setTravelStyle(request.travelStyle());
        saved.setPreferredTransport(request.preferredTransport());
        saved.setPreferredBudgetLevel(request.preferredBudgetLevel());
        saved.setDietary(request.dietary() == null ? List.of() : request.dietary());
        saved.setAccessibility(request.accessibility() == null ? List.of() : request.accessibility());
        return PreferencesDto.from(preferences.save(saved));
    }

    private UserPreferences find(String email) {
        Long userId = currentUser.require(email).getId();
        return preferences.findById(userId).orElseGet(() -> {
            UserPreferences empty = new UserPreferences();
            empty.setUserId(userId);
            return empty;
        });
    }
}
