package com.trippilot.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.trippilot.auth.dto.LoginRequest;
import com.trippilot.common.exception.InvalidCredentialsException;
import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserProfileRepository;
import com.trippilot.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock UserProfileRepository userProfileRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @InjectMocks AuthService authService;

    @Test
    void unknownEmailAndWrongPasswordGiveTheSameError() {
        LoginRequest request = new LoginRequest();
        request.setEmail("someone@example.com");
        request.setPassword("wrong-password");

        when(userRepository.findByEmail("someone@example.com"))
                .thenReturn(Optional.empty(), Optional.of(new User()));
        when(passwordEncoder.matches(any(), any())).thenReturn(false);

        for (int attempt = 0; attempt < 2; attempt++) {
            assertThatThrownBy(() -> authService.login(request))
                    .isInstanceOf(InvalidCredentialsException.class)
                    .hasMessage("Invalid email or password");
        }
    }
}
