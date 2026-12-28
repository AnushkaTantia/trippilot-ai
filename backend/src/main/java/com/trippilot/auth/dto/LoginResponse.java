package com.trippilot.auth.dto;

/** @param expiresIn seconds until the access token must be renewed */
public record LoginResponse(String accessToken, String tokenType, long expiresIn, Long userId, String email,
        String role) { }
