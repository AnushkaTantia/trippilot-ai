package com.trippilot.config;

import java.io.IOException;
import java.security.Principal;
import java.time.Clock;
import java.time.Duration;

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
 * Each limit counts requests per minute. Runs after the login token has been checked.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_SECONDS = 60;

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

    private record Limit(String name, int perMinute) { }

    private Limit limitFor(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean isPost = "POST".equals(request.getMethod());
        if (isPost && path.startsWith("/api/v1/auth/")) {
            return new Limit("auth", limits.auth());
        }
        if (isPost && path.startsWith("/api/v1/planning/") || path.startsWith("/mcp")) {
            return new Limit("planning", limits.planning());
        }
        if (path.startsWith("/api/v1/destinations/")) {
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
            String key = "limit:%s:%s:%d".formatted(limit.name(), who, second / WINDOW_SECONDS);
            if (store.increment(key, Duration.ofSeconds(WINDOW_SECONDS)) > limit.perMinute()) {
                refuse(response, WINDOW_SECONDS - second % WINDOW_SECONDS);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void refuse(HttpServletResponse response, long retryAfterSeconds) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json.writeValueAsString(ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again in a minute.")));
    }
}
