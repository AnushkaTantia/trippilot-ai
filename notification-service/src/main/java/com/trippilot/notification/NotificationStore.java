package com.trippilot.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.notification.TripEvent.Recipient;

@Repository
class NotificationStore {

    record Notification(Long id, Long tripId, String title, String message, LocalDateTime visibleAt, boolean read) { }

    record Email(Long id, String recipient, String title, String message, int attempts) { }

    static final int MAX_EMAIL_ATTEMPTS = 5;
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final int REMINDER_HOURS = 24;

    private final JdbcClient jdbc;
    private final Clock clock;

    NotificationStore(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Kafka may deliver an event more than once; only the first time counts. */
    @Transactional
    public void handle(TripEvent event) {
        int isNew = jdbc.sql("INSERT IGNORE INTO processed_events (event_id) VALUES (?)")
                .param(event.eventId()).update();
        if (isNew == 0) {
            return;
        }
        LocalDateTime now = now();
        Messages.describe(event).ifPresent(message -> event.recipients().forEach(recipient ->
                add(recipient, event.tripId(), message.title(), message.text(), now, false)));

        if (event.type().equals("BookingCancelled")) {
            jdbc.sql("DELETE FROM notifications WHERE trip_id = ? AND is_reminder AND visible_at > ?")
                    .params(event.tripId(), now).update();
        }
        if (event.type().equals("BookingConfirmed")
                && event.data().get("departures") instanceof List<?> departures) {
            departures.forEach(departure -> addReminder(event, (Map<?, ?>) departure, now));
        }
    }

    private void addReminder(TripEvent event, Map<?, ?> departure, LocalDateTime now) {
        LocalDateTime startsAt = LocalDateTime.parse(departure.get("startsAt").toString());
        LocalDateTime remindAt = startsAt.minusHours(REMINDER_HOURS).atZone(INDIA)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        if (remindAt.isAfter(now)) {
            event.recipients().forEach(recipient -> add(recipient, event.tripId(), "You travel tomorrow",
                    departure.get("title") + " leaves at " + startsAt.toLocalTime() + " tomorrow.",
                    remindAt, true));
        }
    }

    private void add(Recipient recipient, Long tripId, String title, String text, LocalDateTime visibleAt,
            boolean reminder) {
        jdbc.sql("""
                INSERT INTO notifications (recipient, trip_id, title, message, visible_at, is_reminder)
                VALUES (?, ?, ?, ?, ?, ?)
                """).params(recipient.email(), tripId, title, text, visibleAt, reminder).update();
    }

    List<Notification> latest(String recipient) {
        return jdbc.sql("""
                SELECT id, trip_id, title, message, visible_at, is_read AS `read` FROM notifications
                WHERE recipient = ? AND visible_at <= ? ORDER BY visible_at DESC, id DESC LIMIT 30
                """).params(recipient, now()).query(Notification.class).list();
    }

    void markAllRead(String recipient) {
        jdbc.sql("UPDATE notifications SET is_read = TRUE WHERE recipient = ? AND visible_at <= ?")
                .params(recipient, now()).update();
    }

    List<Email> dueEmails() {
        return jdbc.sql("""
                SELECT id, recipient, title, message, email_attempts AS attempts FROM notifications
                WHERE email_status = 'PENDING' AND visible_at <= ? ORDER BY visible_at LIMIT 20
                """).param(now()).query(Email.class).list();
    }

    void emailSent(Long id) {
        jdbc.sql("UPDATE notifications SET email_status = 'SENT' WHERE id = ?").param(id).update();
    }

    void emailFailed(Email email) {
        int attempts = email.attempts() + 1;
        jdbc.sql("UPDATE notifications SET email_attempts = ?, email_status = ? WHERE id = ?")
                .params(attempts, attempts >= MAX_EMAIL_ATTEMPTS ? "FAILED" : "PENDING", email.id()).update();
    }

    /** Whole seconds, because the database would round a fraction up into the future. */
    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }
}
