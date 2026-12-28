package com.trippilot.auth.controller;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trippilot.auth.dto.AuthRequests;
import com.trippilot.auth.dto.LoginResponse;
import com.trippilot.auth.dto.RegisterResponse;
import com.trippilot.auth.service.AuthService;
import com.trippilot.auth.service.AuthService.SignedIn;
import com.trippilot.auth.service.LoginSessions;
import com.trippilot.common.exception.InvalidCredentialsException;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * Signing in gives two things: a short access token for the page, and a cookie that gets the next one.
 * Scripts cannot read the cookie, and browsers send it only from our own site and only to these addresses.
 */
@RestController
@RequestMapping(AuthController.PATH)
public class AuthController {

    static final String PATH = "/api/v1/auth";
    static final String COOKIE = "trippilot_session";

    private final AuthService auth;
    private final LoginSessions sessions;
    private final boolean isHttps;

    public AuthController(AuthService auth, LoginSessions sessions, @Value("${trippilot.web-url}") String webUrl) {
        this.auth = auth;
        this.sessions = sessions;
        this.isHttps = webUrl.startsWith("https:");
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RegisterResponse register(@Valid @RequestBody AuthRequests.Register request) {
        return new RegisterResponse(auth.register(request));
    }

    @PostMapping("/register/{id}/code")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void sendNewCode(@PathVariable String id) {
        auth.sendNewCode(id);
    }

    @PostMapping("/register/{id}/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse confirm(@PathVariable String id, @Valid @RequestBody AuthRequests.Confirm request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
            HttpServletResponse response) {
        return signedIn(auth.confirm(id, request.code(), Boolean.TRUE.equals(request.remember()), userAgent), response);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody AuthRequests.Login request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
            HttpServletResponse response) {
        return signedIn(auth.login(request, userAgent), response);
    }

    @PostMapping("/refresh")
    public LoginResponse refresh(@CookieValue(value = COOKIE, required = false) String token,
            HttpServletResponse response) {
        try {
            return signedIn(auth.refresh(token == null ? "" : token), response);
        } catch (InvalidCredentialsException e) {
            setCookie(response, "", Duration.ZERO);
            throw e;
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(value = COOKIE, required = false) String token, HttpServletResponse response) {
        if (token != null) {
            sessions.end(token);
        }
        setCookie(response, "", Duration.ZERO);
    }

    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody AuthRequests.ForgotPassword request) {
        auth.forgotPassword(request.email());
    }

    @PostMapping("/password/reset")
    public LoginResponse resetPassword(@Valid @RequestBody AuthRequests.NewPassword request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent,
            HttpServletResponse response) {
        return signedIn(auth.resetPassword(request, userAgent), response);
    }

    /** Where this person is signed in */
    @GetMapping("/sessions")
    public List<LoginSessions.Device> devices(@AuthenticationPrincipal Jwt jwt) {
        return sessions.devices(jwt.getSubject(), sessionId(jwt));
    }

    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endSession(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        sessions.end(jwt.getSubject(), id);
    }

    /** Ends all other logins */
    @DeleteMapping("/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endOtherSessions(@AuthenticationPrincipal Jwt jwt) {
        sessions.endOthers(jwt.getSubject(), sessionId(jwt));
    }

    private static Long sessionId(Jwt jwt) {
        return jwt.getClaim("sid") instanceof Number id ? id.longValue() : -1L;
    }

    private LoginResponse signedIn(SignedIn login, HttpServletResponse response) {
        // Without an age, the cookie goes away with the browser.
        setCookie(response, login.session().token(),
                login.session().remember() ? LoginSessions.REMEMBERED : Duration.ofSeconds(-1));
        return login.response();
    }

    private void setCookie(HttpServletResponse response, String value, Duration age) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(isHttps).sameSite("Strict").path(PATH).maxAge(age).build().toString());
    }
}
