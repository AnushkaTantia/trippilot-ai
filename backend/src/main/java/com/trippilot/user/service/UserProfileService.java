package com.trippilot.user.service;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;

import com.trippilot.user.dto.UserProfileResponse;
import com.trippilot.user.entity.User;
import com.trippilot.user.entity.UserProfile;
import com.trippilot.user.repository.UserProfileRepository;
import com.trippilot.user.repository.UserRepository;
import com.trippilot.user.dto.UpdateProfileRequest;


@Service
public class UserProfileService {
	
	private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final Consents consents;
    private final Admins admins;

    public UserProfileService(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            Consents consents,
            Admins admins) {

        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.consents = consents;
        this.admins = admins;
    }

    @Transactional
    public void agreeToPolicies(String authenticatedEmail, String version) {
        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        consents.agree(user.getId(), version);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getMyProfile(String authenticatedEmail) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        UserProfile profile = userProfileRepository.findById(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("User profile not found"));

        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getPhone(),
                profile.getProfileImageUrl(),
                profile.getBio(),
                consents.isCurrent(user.getId()),
                admins.isAdmin(user.getEmail())
        );
    }
    
    @Transactional
    public UserProfileResponse updateMyProfile(
            String authenticatedEmail,
            UpdateProfileRequest request) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        UserProfile profile = userProfileRepository.findById(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("User profile not found"));

        if (request.getFirstName() != null) {
            profile.setFirstName(request.getFirstName().trim());
        }

        if (request.getLastName() != null) {
            profile.setLastName(request.getLastName().trim());
        }

        if (request.getPhone() != null) {
            profile.setPhone(request.getPhone());
        }

        if (request.getBio() != null) {
            profile.setBio(request.getBio());
        }

        if (request.getProfileImageUrl() != null) {
            profile.setProfileImageUrl(request.getProfileImageUrl());
        }

        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getPhone(),
                profile.getProfileImageUrl(),
                profile.getBio(),
                consents.isCurrent(user.getId()),
                admins.isAdmin(user.getEmail())
        );
    }

}
