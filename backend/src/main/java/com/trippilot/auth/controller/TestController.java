package com.trippilot.auth.controller;

import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/test")
public class TestController {
	
	@GetMapping("/protected")
    public Map<String, Object> protectedEndpoint(
            @AuthenticationPrincipal Jwt jwt) {

        return Map.of(
                "message", "You have accessed a protected endpoint successfully!",
                "userId", jwt.getClaim("userId"),
                "email", jwt.getSubject(),
                "role", jwt.getClaim("role")
        );
    }
}
