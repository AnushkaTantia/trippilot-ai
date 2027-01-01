package com.trippilot.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.notification.TripEvent.Recipient;

@Repository
class NotificationStore {

    record Notification(Long id, Long tripId, String title, String message, LocalDateTime visibleAt, boolean read) { }

    record Email(Long id, String recipient, String replyTo, String title, String message, int attempts) { }

    static final int MAX_EMAIL_ATTEMPTS = 5;
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final int REMINDER_HOURS = 24;
    /** Travel that people booked elsewhere replaces its older reminders. */
    private static final String OWN_TRAVEL = "OwnTravelChanged";
    private static final Set<String> REMINDERS_END = Set.of("BookingCancelled", "BookingItemCancelled",
            "TripDeleted", OWN_TRAVEL);
    private static final Set<String> REMINDERS_START = Set.of("BookingConfirmed", "BookingItemCancelled", OWN_TRAVEL);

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
        followAccount(event);
        Messages.describe(event).ifPresent(message -> event.recipients().forEach(recipient ->
                add(recipient, event.tripId(), event.text("replyTo"), message.title(), message.text(), now, false)));

        if (REMINDERS_END.contains(event.type())) {
            jdbc.sql("DELETE FROM notifications WHERE trip_id = ? AND is_reminder AND visible_at > ?")
                    .params(event.tripId(), now).update();
        }
        if (REMINDERS_START.contains(event.type())
                && event.data().get("departures") instanceof List<?> departures) {
            departures.forEach(departure -> addReminder(event, (Map<?, ?>) departure, now));
        }
    }

    /** Messages belong to an email address, so they move or go away with it. */
    private void followAccount(TripEvent event) {
        if (event.type().equals("EmailChanged")) {
            event.recipients().forEach(old -> jdbc
                    .sql("UPDATE notifications SET recipient = ? WHERE recipient = ? AND trip_id IS NOT NULL")
                    .params(event.text("email"), old.email()).update());
        }
        if (event.type().equals("AccountDeleted")) {
            event.recipients().forEach(old -> jdbc.sql("DELETE FROM notifications WHERE recipient = ?")
                    .param(old.email()).update());
        }
    }

    private void addReminder(TripEvent event, Map<?, ?> departure, LocalDateTime now) {
        LocalDateTime startsAt = LocalDateTime.parse(departure.get("startsAt").toString());
        LocalDateTime remindAt = startsAt.minusHours(REMINDER_HOURS).atZone(INDIA)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        // Only the ticket knows when a train, bus or flight that was booked elsewhere really leaves.
        String text = event.type().equals(OWN_TRAVEL)
                ? departure.get("title") + " is tomorrow. Check the exact time and place on your ticket."
                : departure.get("title") + " leaves at " + startsAt.toLocalTime() + " tomorrow.";
        if (remindAt.isAfter(now)) {
            event.recipients().forEach(recipient -> add(recipient, event.tripId(), "", "You travel tomorrow",
                    text, remindAt, true));
        }
    }

    private void add(Recipient recipient, Long tripId, String replyTo, String title, String text,
            LocalDateTime visibleAt, boolean reminder) {
        jdbc.sql("""
                INSERT INTO notifications (recipient, trip_id, reply_to, title, message, visible_at, is_reminder)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """).params(recipient.email(), tripId, replyTo.isEmpty() ? null : replyTo, title, text,
                        visibleAt, reminder).update();
    }

    List<Notification> latest(String recipient) {
        return jdbc.sql("""
                SELECT id, trip_id, title, message, visible_at, is_read AS `read` FROM notifications
                WHERE recipient = ? AND trip_id IS NOT NULL AND visible_at <= ? ORDER BY visible_at DESC, id DESC LIMIT 30
                """).params(recipient, now()).query(Notification.class).list();
    }

    void markAllRead(String recipient) {
        jdbc.sql("UPDATE notifications SET is_read = TRUE WHERE recipient = ? AND visible_at <= ?")
                .params(recipient, now()).update();
    }

    List<Email> dueEmails() {
        return jdbc.sql("""
                SELECT id, recipient, reply_to, title, message, email_attempts AS attempts FROM notifications
                WHERE email_status = 'PENDING' AND visible_at <= ? AND (email_retry_at IS NULL OR email_retry_at <= ?)
                ORDER BY visible_at LIMIT 20
                """).params(now(), now()).query(Email.class).list();
    }

    void emailSent(Long id) {
        // Codes and links do not stay in the database.
        jdbc.sql("DELETE FROM notifications WHERE id = ? AND trip_id IS NULL").param(id).update();
        jdbc.sql("UPDATE notifications SET email_status = 'SENT' WHERE id = ?").param(id).update();
    }

    /** Tries again after 30 seconds, then 2, 8 and 32 minutes. */
    void emailFailed(Email email) {
        int attempts = email.attempts() + 1;
        boolean givesUp = attempts >= MAX_EMAIL_ATTEMPTS;
        if (givesUp) {
            jdbc.sql("DELETE FROM notifications WHERE id = ? AND trip_id IS NULL").param(email.id()).update();
        }
        jdbc.sql("UPDATE notifications SET email_attempts = ?, email_status = ?, email_retry_at = ? WHERE id = ?")
                .params(attempts, givesUp ? "FAILED" : "PENDING",
                        now().plusSeconds(30L << 2 * (attempts - 1)), email.id()).update();
    }

    /** Whole seconds, because the database would round a fraction up into the future. */
    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }
}
