package com.trippilot.monitoring;

import java.io.File;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.trippilot.auth.service.AccountEmails;
import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.support.SupportService;

/**
 * Looks every minute whether something is wrong, and sends an email when it starts and when it is over. It cannot tell
 * when this server or the emails are broken. For that, something outside asks {@link StatusController}.
 */
@Service
@EnableConfigurationProperties(Alarms.Settings.class)
public class Alarms {

    /**
     * @param email         who is told, otherwise the address of the operator
     * @param errorPercent  failed requests within ten minutes, if there are at least five
     * @param slowPercent   slow requests within ten minutes, if there were at least twenty
     * @param aiTokensADay  of all people together, because every token costs money
     * @param freeDiskMb    less than this is too little
     */
    @ConfigurationProperties("trippilot.alarms")
    record Settings(@DefaultValue("") String email, @DefaultValue("2") int errorPercent,
            @DefaultValue("20") int slowPercent, @DefaultValue("2000000") long aiTokensADay,
            @DefaultValue("1000") long freeDiskMb) { }

    public record Alarm(String name, String title, String text, LocalDateTime startedAt, LocalDateTime endedAt) { }

    /** Its emails would wait together with all others, so it must be seen from outside. */
    public static final String EMAILS_WAIT = "EMAILS_WAIT";
    private static final String NEW_MISTAKE = "NEW_MISTAKE";
    private static final int WINDOW_MINUTES = 10;
    private static final int EMAIL_MINUTES = 10;
    private static final int NEW_MISTAKE_MINUTES = 30;
    private static final int STUCK_ATTEMPTS = 5;
    private static final int ANSWER_DAYS = 20;
    private static final Duration QUIET = Duration.ofHours(1);
    private static final Duration WATCHER_SILENT = Duration.ofMinutes(10);

    private static final Logger log = LoggerFactory.getLogger(Alarms.class);

    private record Found(String title, String text) { }

    private record Counts(long requests, long errors, long slow) { }

    private final JdbcClient jdbc;
    private final AccountEmails emails;
    private final ProviderCalls providers;
    private final SupportService support;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final Settings settings;
    private final boolean sendsEvents;
    private final String webUrl;
    private volatile Instant lastLook;

    Alarms(JdbcClient jdbc, AccountEmails emails, ProviderCalls providers, SupportService support,
            TransactionTemplate transaction, Clock clock, Settings settings,
            @Value("${trippilot.events.enabled}") boolean sendsEvents, @Value("${trippilot.web-url}") String webUrl) {
        this.jdbc = jdbc;
        this.emails = emails;
        this.providers = providers;
        this.support = support;
        this.transaction = transaction;
        this.clock = clock;
        this.settings = settings;
        this.sendsEvents = sendsEvents;
        this.webUrl = webUrl;
        this.lastLook = clock.instant();
    }

    /** Alarms that are on first, then the last ones that are over. */
    public List<Alarm> list() {
        return jdbc.sql("""
                SELECT name, title, text, started_at, ended_at FROM alarms
                ORDER BY ended_at IS NOT NULL, GREATEST(started_at, COALESCE(ended_at, started_at)) DESC LIMIT 20""")
                .query(Alarm.class).list();
    }

    /** Whether somebody outside should call for help, because the emails about it would not arrive. */
    boolean isSilent() {
        return lastLook.plus(WATCHER_SILENT).isBefore(clock.instant())
                || jdbc.sql("SELECT COUNT(*) FROM alarms WHERE name = ? AND ended_at IS NULL")
                        .param(EMAILS_WAIT).query(Integer.class).single() > 0;
    }

    public int emailsWaiting() {
        return !sendsEvents ? 0 : jdbc.sql("SELECT COUNT(*) FROM outbox_events WHERE published_at IS NULL")
                .query(Integer.class).single();
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
    public void look() {
        Map<String, Found> found = new LinkedHashMap<>();
        lookAtRequests(found);
        lookAtMistakes(found);
        lookAtWork(found);
        lookAtProviders(found);
        lookAtLimits(found);

        found.forEach((name, problem) -> transaction.executeWithoutResult(status -> start(name, problem)));
        jdbc.sql("SELECT name, title, text, started_at, ended_at FROM alarms WHERE ended_at IS NULL")
                .query(Alarm.class).list().stream().filter(alarm -> !found.containsKey(alarm.name()))
                .forEach(alarm -> transaction.executeWithoutResult(status -> end(alarm)));
        lastLook = clock.instant();
    }

    private void lookAtRequests(Map<String, Found> found) {
        Counts last = jdbc.sql("""
                SELECT COALESCE(SUM(requests), 0) AS requests, COALESCE(SUM(errors), 0) AS errors,
                    COALESCE(SUM(slow), 0) AS slow FROM request_counts WHERE started_at >= ?""")
                .param(now().minusMinutes(WINDOW_MINUTES)).query(Counts.class).single();
        if (last.errors() >= 5 && last.errors() * 100 >= last.requests() * settings.errorPercent()) {
            found.put("MANY_ERRORS", new Found("Many requests fail",
                    "%d of %d requests in the last minutes ended with an error of the server."
                            .formatted(last.errors(), last.requests())));
        }
        if (last.requests() >= 20 && last.slow() * 100 >= last.requests() * settings.slowPercent()) {
            found.put("SLOW", new Found("TripPilot is slow",
                    "%d of %d requests in the last minutes took longer than %d seconds."
                            .formatted(last.slow(), last.requests(), Traffic.SLOW_SECONDS)));
        }
    }

    private void lookAtMistakes(Map<String, Found> found) {
        List<String> mistakes = jdbc.sql("""
                SELECT CONCAT(type, ' in ', place) FROM app_errors
                WHERE source = 'SERVER' AND solved_at IS NULL AND noticed_at > ? ORDER BY noticed_at DESC LIMIT 3""")
                .param(now().minusMinutes(NEW_MISTAKE_MINUTES)).query(String.class).list();
        if (!mistakes.isEmpty()) {
            found.put(NEW_MISTAKE, new Found("A new mistake in the software", String.join("; ", mistakes)));
        }
    }

    private void lookAtWork(Map<String, Found> found) {
        int stuck = jdbc.sql("SELECT COUNT(*) FROM checkouts WHERE next_run_at IS NOT NULL AND attempts >= ?")
                .param(STUCK_ATTEMPTS).query(Integer.class).single();
        if (stuck > 0) {
            found.put("PAYMENT_STUCK", new Found("A payment or refund does not go on",
                    "%d payments were tried %d times or more. TripPilot goes on trying."
                            .formatted(stuck, STUCK_ATTEMPTS)));
        }
        if (sendsEvents && jdbc.sql("""
                SELECT COUNT(*) FROM outbox_events WHERE published_at IS NULL
                    AND created_at < CURRENT_TIMESTAMP - INTERVAL ? MINUTE""")
                .param(EMAIL_MINUTES).query(Integer.class).single() > 0) {
            found.put(EMAILS_WAIT, new Found("No emails go out",
                    "Emails and messages wait for more than %d minutes. New accounts get no code."
                            .formatted(EMAIL_MINUTES)));
        }
        int unanswered = jdbc.sql("SELECT COUNT(*) FROM contact_messages WHERE closed_at IS NULL AND created_at < ?")
                .param(now().minusDays(ANSWER_DAYS)).query(Integer.class).single();
        if (unanswered > 0) {
            found.put("MESSAGES_WAIT", new Found("Somebody waits for an answer",
                    "%d messages are older than %d days. Complaints need an answer within one month."
                            .formatted(unanswered, ANSWER_DAYS)));
        }
    }

    private void lookAtProviders(Map<String, Found> found) {
        providers.failing(Duration.ofMinutes(WINDOW_MINUTES)).forEach(name -> found.put("PROVIDER " + name,
                new Found(name + " does not answer", "Plans leave out what comes from there, or use what we know.")));
    }

    private void lookAtLimits(Map<String, Found> found) {
        long tokens = jdbc.sql("SELECT COALESCE(SUM(input_tokens + output_tokens), 0) FROM ai_usage WHERE created_at >= ?")
                .param(now().toLocalDate().atStartOfDay()).query(Long.class).single();
        if (tokens >= settings.aiTokensADay()) {
            found.put("AI_COST", new Found("The AI is used a lot today",
                    "%,d tokens so far, more than the limit of %,d that you set."
                            .formatted(tokens, settings.aiTokensADay())));
        }
        long free = new File(".").getAbsoluteFile().getUsableSpace() / 1_000_000;
        if (free < settings.freeDiskMb()) {
            found.put("DISK", new Found("The disk is almost full", "%d MB are left.".formatted(free)));
        }
    }

    /** When several copies of this service look at the same time, only the one that changes the row sends an email. */
    private void start(String name, Found problem) {
        LocalDateTime now = now();
        int isNew = jdbc.sql("INSERT IGNORE INTO alarms (name, title, text, started_at, told_at) VALUES (?, ?, ?, ?, ?)")
                .params(name, problem.title(), problem.text(), now, now).update();
        if (isNew == 0) {
            int again = jdbc.sql("""
                    UPDATE alarms SET title = ?, text = ?, started_at = ?, ended_at = NULL
                    WHERE name = ? AND ended_at IS NOT NULL""")
                    .params(problem.title(), problem.text(), now, name).update();
            if (again == 0) {
                jdbc.sql("UPDATE alarms SET text = ? WHERE name = ?").params(problem.text(), name).update();
                return;
            }
            // Something that comes and goes is one problem, not twenty emails.
            if (jdbc.sql("UPDATE alarms SET told_at = ? WHERE name = ? AND (told_at IS NULL OR told_at < ?)")
                    .params(now, name, now.minus(QUIET)).update() == 0) {
                return;
            }
        }
        log.warn("Alarm: {}. {}", problem.title(), problem.text());
        tell("Alarm", problem.title(), problem.text());
    }

    private void end(Alarm alarm) {
        int ended = jdbc.sql("UPDATE alarms SET ended_at = ? WHERE name = ? AND ended_at IS NULL")
                .params(now(), alarm.name()).update();
        // That a mistake is no longer new does not mean that it is solved.
        if (ended > 0 && !alarm.name().equals(NEW_MISTAKE)) {
            log.info("Alarm is over: {}", alarm.title());
            tell("AlarmOver", alarm.title(), alarm.text());
        }
    }

    private void tell(String type, String title, String text) {
        String email = settings.email().isBlank() ? support.operator().email() : settings.email().trim();
        if (email != null) {
            emails.send(email, type, Map.of("title", title, "text", text, "link", webUrl + "/admin"));
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
