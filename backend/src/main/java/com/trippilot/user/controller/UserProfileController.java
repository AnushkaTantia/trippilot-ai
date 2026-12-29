package com.trippilot.user.controller;
import com.trippilot.user.dto.UpdateProfileRequest;

import java.util.Map;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.user.dto.UserProfileResponse;
import com.trippilot.user.service.PersonalData;
import com.trippilot.user.service.UserProfileService;

@RestController
@RequestMapping("/api/v1/users")
public class UserProfileController {
	
	private final UserProfileService userProfileService;

    private final PersonalData personalData;

    public UserProfileController(UserProfileService userProfileService, PersonalData personalData) {
        this.userProfileService = userProfileService;
        this.personalData = personalData;
    }

    @GetMapping("/me")
    public UserProfileResponse getMyProfile(
            @AuthenticationPrincipal Jwt jwt) {

        return userProfileService.getMyProfile(jwt.getSubject());
    }
    
    /** Everything about this person, as a file. */
    @GetMapping("/me/data")
    public ResponseEntity<Map<String, Object>> getMyData(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"trippilot-my-data.json\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(personalData.of(jwt.getSubject()));
    }

    @PutMapping("/me")
    public UserProfileResponse updateMyProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {

        return userProfileService.updateMyProfile(
                jwt.getSubject(),
                request
        );
    }
}
