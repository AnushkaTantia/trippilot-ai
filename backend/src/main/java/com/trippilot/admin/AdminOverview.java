package com.trippilot.admin;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.monitoring.Alarms;

/** How TripPilot is doing, and what went wrong. */
@Service
class AdminOverview {

    private static final int HOURS = 24;

    record Numbers(int people, int newPeople, int trips, int newTrips, int visitorPlans, int ownBookings,
            long aiTokensToday, int openMessages, int openMistakes, int stuckPayments) { }

    /** @param startedAt in UTC */
    record Hour(LocalDateTime startedAt, int requests, int errors, int slow, int refused) { }

    /** @param state OK, PROBLEM or OFF */
    record Part(String name, String state, String text) { }

    record Overview(List<Alarms.Alarm> alarms, Numbers numbers, List<Hour> hours, List<Part> parts) { }

    record Mistake(Long id, String source, String type, String place, String message, String stack, String requestId,
            int times, LocalDateTime firstSeenAt, LocalDateTime lastSeenAt, LocalDateTime solvedAt) { }

    record StuckPayment(Long id, String tripTitle, String status, int attempts, LocalDateTime nextRunAt) { }

    record Problems(List<Alarms.Alarm> alarms, List<Mistake> mistakes, List<StuckPayment> payments) { }

    private final JdbcClient jdbc;
    private final Alarms alarms;
    private final ProviderCalls providers;
    private final Clock clock;
    private final boolean sendsEvents;
    private final boolean usesRedis;
    private final boolean demoBooking;
    private final String aiKey;

    AdminOverview(JdbcClient jdbc, Alarms alarms, ProviderCalls providers, Clock clock,
            @Value("${trippilot.events.enabled}") boolean sendsEvents,
            @Value("${trippilot.redis.enabled}") boolean usesRedis,
            @Value("${trippilot.demo-booking}") boolean demoBooking,
            @Value("${spring.ai.openai.api-key}") String aiKey) {
        this.jdbc = jdbc;
        this.alarms = alarms;
        this.providers = providers;
        this.clock = clock;
        this.sendsEvents = sendsEvents;
        this.usesRedis = usesRedis;
        this.demoBooking = demoBooking;
        this.aiKey = aiKey;
    }

    @Transactional(readOnly = true)
    public Overview overview() {
        LocalDateTime week = now().minusDays(7);
        Numbers numbers = jdbc.sql("""
                SELECT (SELECT COUNT(*) FROM users WHERE status <> 'DELETED') AS people,
                    (SELECT COUNT(*) FROM users WHERE status <> 'DELETED' AND created_at >= :week) AS new_people,
                    (SELECT COUNT(*) FROM trips) AS trips,
                    (SELECT COUNT(*) FROM trips WHERE created_at >= :week) AS new_trips,
                    (SELECT COUNT(*) FROM guest_plans) AS visitor_plans,
                    (SELECT COUNT(*) FROM own_bookings) AS own_bookings,
                    (SELECT COALESCE(SUM(input_tokens + output_tokens), 0) FROM ai_usage WHERE created_at >= :today)
                        AS ai_tokens_today,
                    (SELECT COUNT(*) FROM contact_messages WHERE closed_at IS NULL) AS open_messages,
                    (SELECT COUNT(*) FROM app_errors WHERE solved_at IS NULL) AS open_mistakes,
                    (SELECT COUNT(*) FROM checkouts WHERE next_run_at IS NOT NULL AND attempts > 0) AS stuck_payments""")
                .param("week", week).param("today", now().toLocalDate().atStartOfDay())
                .query(Numbers.class).single();
        return new Overview(alarms.list(), numbers, hours(), parts());
    }

    /** Every hour of the last day, also those in which nobody came. */
    private List<Hour> hours() {
        LocalDateTime first = now().truncatedTo(ChronoUnit.HOURS).minusHours(HOURS - 1L);
        Map<LocalDateTime, Hour> counted = new HashMap<>();
        jdbc.sql("""
                SELECT CAST(DATE_FORMAT(started_at, '%Y-%m-%d %H:00:00') AS DATETIME) AS started_at,
                    SUM(requests) AS requests, SUM(errors) AS errors, SUM(slow) AS slow, SUM(refused) AS refused
                FROM request_counts WHERE started_at >= ? GROUP BY 1""")
                .param(first).query(Hour.class).list().forEach(hour -> counted.put(hour.startedAt(), hour));
        List<Hour> hours = new ArrayList<>();
        for (int i = 0; i < HOURS; i++) {
            LocalDateTime start = first.plusHours(i);
            hours.add(counted.getOrDefault(start, new Hour(start, 0, 0, 0, 0)));
        }
        return hours;
    }

    private List<Part> parts() {
        List<Part> parts = new ArrayList<>();
        parts.add(new Part("Database", "OK", "Answers"));
        int waiting = alarms.emailsWaiting();
        boolean emailsWait = alarms.list().stream()
                .anyMatch(alarm -> alarm.endedAt() == null && alarm.name().equals(Alarms.EMAILS_WAIT));
        parts.add(!sendsEvents ? new Part("Emails", "OFF", "No emails are sent. Codes are only in the log")
                : emailsWait ? new Part("Emails", "PROBLEM", waiting + " messages wait")
                : new Part("Emails", "OK", waiting == 0 ? "Nothing waits" : waiting + " on their way"));
        parts.add("not-configured".equals(aiKey) || aiKey.isBlank()
                ? new Part("AI planner", "OFF", "No key is set. People plan with the form")
                : new Part("AI planner", "OK", "A key is set"));
        parts.add(usesRedis ? new Part("Redis", "OK", "Shares limits between servers")
                : new Part("Redis", "OFF", "Limits are kept in this server"));
        parts.add(demoBooking ? new Part("Demo booking", "OK", "Switched on. Never for the public")
                : new Part("Demo booking", "OFF", "People book on the real websites"));
        providers.working().forEach((name, works) -> parts.add(works ? new Part(name, "OK", "Answers")
                : new Part(name, "PROBLEM", "Does not answer")));
        return parts;
    }

    @Transactional(readOnly = true)
    public Problems problems() {
        return new Problems(alarms.list(), jdbc.sql("""
                SELECT id, source, type, place, message, stack, request_id, times, first_seen_at, last_seen_at, solved_at
                FROM app_errors ORDER BY solved_at IS NOT NULL, last_seen_at DESC, id DESC LIMIT 100""")
                .query(Mistake.class).list(), jdbc.sql("""
                SELECT id, trip_title, status, attempts, next_run_at FROM checkouts
                WHERE next_run_at IS NOT NULL AND attempts > 0 ORDER BY attempts DESC, id LIMIT 50""")
                .query(StuckPayment.class).list());
    }

    /** If it happens again, it comes back. */
    @Transactional
    public void solved(Long mistakeId) {
        if (jdbc.sql("UPDATE app_errors SET solved_at = ? WHERE id = ? AND solved_at IS NULL")
                .params(now(), mistakeId).update() == 0) {
            throw new ConflictException("The list has changed. Please load the page again.");
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
