package com.trippilot.config;

import java.io.IOException;
import java.security.Principal;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.filter.OncePerRequestFilter;

import com.trippilot.common.store.SharedStore;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Limits what can be guessed (passwords) and what costs money or time (planning, place searches).
 * Runs after the login token has been checked.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private static final long MINUTE = 60;
    private static final long HOUR = 3600;
    private static final int ERRORS_PER_HOUR = 30;
    /** Every open page asks for these, and their tokens are too long to guess. */
    private static final Set<String> KEEPS_SIGNED_IN = Set.of("/api/v1/auth/refresh", "/api/v1/auth/logout");
    private static final String GUEST_PLANS = "/api/v1/planning/guest-plans";

    private final SharedStore store;
    private final RateLimits limits;
    private final Clock clock;
    private final JsonMapper json;

    RateLimitFilter(SharedStore store, RateLimits limits, Clock clock, JsonMapper json) {
        this.store = store;
        this.limits = limits;
        this.clock = clock;
        this.json = json;
    }

    private record Limit(String name, int requests, long windowSeconds, String message) {

        Limit(String name, int perMinute) {
            this(name, perMinute, MINUTE, "Too many requests. Please try again in a minute.");
        }
    }

    private Limit limitFor(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean isPost = "POST".equals(request.getMethod());
        // Admins type their password again to change something about a person.
        if (isPost && (path.startsWith("/api/v1/auth/") && !KEEPS_SIGNED_IN.contains(path)
                || path.startsWith("/api/v1/admin/people/") || path.startsWith("/api/v1/admin/payments/"))) {
            return new Limit("auth", limits.auth());
        }
        if (isPost && path.equals(GUEST_PLANS)) {
            return new Limit("guest", limits.guestPlansPerHour(), HOUR,
                    "Many plans were made from your network. Create a free account to go on, or try again in an hour.");
        }
        if (isPost && path.equals("/api/v1/support/messages")) {
            return new Limit("messages", limits.messagesPerHour(), HOUR,
                    "We got several messages from you. Please try again in an hour.");
        }
        if (isPost && path.equals("/api/v1/support/errors")) {
            return new Limit("errors", ERRORS_PER_HOUR, HOUR, "Thank you, that is enough.");
        }
        boolean isPlanning = isPost || "PUT".equals(request.getMethod());
        if (isPlanning && path.startsWith("/api/v1/planning/") || path.startsWith("/mcp")) {
            return new Limit("planning", limits.planning());
        }
        if (path.startsWith("/api/v1/destinations/") || path.startsWith(GUEST_PLANS)) {
            return new Limit("search", limits.search());
        }
        return null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Limit limit = limitFor(request);
        if (limit != null) {
            Principal user = request.getUserPrincipal();
            String who = user != null ? "user:" + user.getName() : "ip:" + request.getRemoteAddr();
            long second = clock.instant().getEpochSecond();
            String key = "limit:%s:%s:%d".formatted(limit.name(), who, second / limit.windowSeconds());
            if (store.increment(key, Duration.ofSeconds(limit.windowSeconds())) > limit.requests()) {
                refuse(response, limit.message(), limit.windowSeconds() - second % limit.windowSeconds());
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void refuse(HttpServletResponse response, String message, long retryAfterSeconds) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json.writeValueAsString(ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, message)));
    }
}
