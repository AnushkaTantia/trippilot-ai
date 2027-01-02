package com.trippilot.monitoring;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Counts requests, and how many of them failed, took long or were refused. The numbers go to the database every
 * minute, so that they survive a restart and add up when several copies of this service run.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class Traffic extends OncePerRequestFilter {

    static final int SLOW_SECONDS = 5;
    private static final int STEP_MINUTES = 5;
    private static final int KEPT_DAYS = 30;

    private final JdbcClient jdbc;
    private final Clock clock;
    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicInteger errors = new AtomicInteger();
    private final AtomicInteger slow = new AtomicInteger();
    private final AtomicInteger refused = new AtomicInteger();

    Traffic(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Checks by machines and the admin area itself would hide what travellers see. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/") || path.startsWith("/api/v1/admin/") || path.equals(StatusController.PATH);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        boolean isFinished = false;
        try {
            chain.doFilter(request, response);
            isFinished = true;
        } finally {
            requests.incrementAndGet();
            if (!isFinished || response.getStatus() >= 500) {
                errors.incrementAndGet();
            }
            if (response.getStatus() == HttpStatus.TOO_MANY_REQUESTS.value()) {
                refused.incrementAndGet();
            }
            // Conversations with the planner go on in the background and do not count as slow.
            if (TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start) >= SLOW_SECONDS) {
                slow.incrementAndGet();
            }
        }
    }

    @Scheduled(fixedDelayString = "PT1M")
    public void store() {
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.MINUTES);
        jdbc.sql("""
                INSERT INTO request_counts (started_at, requests, errors, slow, refused) VALUES (?, ?, ?, ?, ?) AS new
                ON DUPLICATE KEY UPDATE requests = request_counts.requests + new.requests,
                    errors = request_counts.errors + new.errors, slow = request_counts.slow + new.slow,
                    refused = request_counts.refused + new.refused""")
                .params(now.minusMinutes(now.getMinute() % STEP_MINUTES), requests.getAndSet(0), errors.getAndSet(0),
                        slow.getAndSet(0), refused.getAndSet(0)).update();
    }

    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT5M")
    public void deleteOld() {
        jdbc.sql("DELETE FROM request_counts WHERE started_at < ?")
                .param(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).minusDays(KEPT_DAYS)).update();
    }
}
