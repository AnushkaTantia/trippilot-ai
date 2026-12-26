package com.trippilot.user.controller;
import com.trippilot.user.dto.UpdateProfileRequest;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.user.dto.UserProfileResponse;
import com.trippilot.user.service.UserProfileService;

@RestController
@RequestMapping("/api/v1/users")
public class UserProfileController {
	
	private final UserProfileService userProfileService;

    public UserProfileController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping("/me")
    public UserProfileResponse getMyProfile(
            @AuthenticationPrincipal Jwt jwt) {

        return userProfileService.getMyProfile(jwt.getSubject());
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
