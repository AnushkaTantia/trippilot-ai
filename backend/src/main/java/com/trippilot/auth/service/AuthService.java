package com.trippilot.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.auth.dto.LoginRequest;
import com.trippilot.auth.dto.LoginResponse;
import com.trippilot.auth.dto.RegisterRequest;
import com.trippilot.auth.dto.RegisterResponse;
import com.trippilot.common.exception.DuplicateEmailException;
import com.trippilot.user.entity.User;
import com.trippilot.user.entity.UserProfile;
import com.trippilot.user.repository.UserProfileRepository;
import com.trippilot.user.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import com.trippilot.common.exception.InvalidCredentialsException;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    public AuthService(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // ---------------- REGISTER ----------------

    @Transactional
    public RegisterResponse register(RegisterRequest request) {

        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("Email is already registered");
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole("USER");
        user.setStatus("ACTIVE");
        user.setEmailVerified(false);

        User savedUser = userRepository.save(user);

        UserProfile profile = new UserProfile();
        profile.setUserId(savedUser.getId());
        profile.setFirstName(request.getFirstName().trim());

        if (request.getLastName() != null) {
            profile.setLastName(request.getLastName().trim());
        }

        userProfileRepository.save(profile);

        return new RegisterResponse(
                savedUser.getId(),
                savedUser.getEmail(),
                "Registration successful"
        );
    }

    // ---------------- LOGIN ----------------

    public LoginResponse login(LoginRequest request) {

        String normalizedEmail = request.getEmail().trim().toLowerCase();

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException(
                        "Invalid email or password"
                ));

        boolean passwordMatches = passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash()
        );

        if (!passwordMatches) {
        	throw new InvalidCredentialsException("Invalid email or password");
        }

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new InvalidCredentialsException("Account is not active");
        }

        String token = jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                user.getRole()
        );

        return new LoginResponse(
                token,
                "Bearer",
                jwtExpiration / 1000,
                user.getId(),
                user.getEmail(),
                user.getRole()
        );
    }
}