package com.trippilot.user.dto;

import java.util.List;

import com.trippilot.user.entity.UserPreferences;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PreferencesDto(
        @Size(max = 50) String travelStyle,
        @Pattern(regexp = "ANY|TRAIN|FLIGHT|BUS|ROAD") String preferredTransport,
        @Pattern(regexp = "BUDGET|STANDARD|PREMIUM") String preferredBudgetLevel,
        @Size(max = 10) List<@Size(max = 100) String> dietary,
        @Size(max = 10) List<@Size(max = 100) String> accessibility) {

    public static PreferencesDto from(UserPreferences preferences) {
        return new PreferencesDto(preferences.getTravelStyle(), preferences.getPreferredTransport(),
                preferences.getPreferredBudgetLevel(), preferences.getDietary(), preferences.getAccessibility());
    }
}
