package com.trippilot.support;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.auth.service.AccountEmails;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.user.service.CurrentUser;

/** Messages from people to those who run TripPilot. */
@Service
public class SupportService {

    public enum Topic {
        QUESTION("Question"), PROBLEM("Problem"), COMPLAINT("Complaint"), MY_DATA("Personal data"), IDEA("Idea");

        private final String label;

        Topic(String label) {
            this.label = label;
        }
    }

    /** @param answerBy the law gives one month */
    public record Received(String reference, Long userId, String name, String email, String topic, String message,
            LocalDateTime createdAt, LocalDateTime answerBy, String answer, LocalDateTime closedAt) { }

    /** Who runs this website. The policies name them. The email address is null until one is set. */
    public record Operator(String name, String email) { }

    private static final Logger log = LoggerFactory.getLogger(SupportService.class);
    /** Without letters and numbers that look alike, because people read it out on the phone. */
    private static final String SIGNS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 7;

    private final JdbcClient jdbc;
    private final CurrentUser currentUser;
    private final AccountEmails emails;
    private final Clock clock;
    private final Operator operator;
    private final SecureRandom random = new SecureRandom();

    SupportService(JdbcClient jdbc, CurrentUser currentUser, AccountEmails emails, Clock clock,
            @Value("${trippilot.operator.name}") String name, @Value("${trippilot.operator.email}") String email) {
        this.jdbc = jdbc;
        this.currentUser = currentUser;
        this.emails = emails;
        this.clock = clock;
        this.operator = new Operator(name.isBlank() ? "TripPilot" : name.trim(), email.isBlank() ? null : email.trim());
    }

    public Operator operator() {
        return operator;
    }

    /**
     * Keeps the message, sends it to the operator, and confirms it to the writer.
     *
     * @param account the address of the person who is signed in, or null. Then the answer goes there and nowhere else.
     * @return the number to ask about it later
     */
    @Transactional
    public String send(String account, SupportController.Message message) {
        String email = account != null ? account : message.email().trim().toLowerCase(Locale.ROOT);
        Long userId = account == null ? null : currentUser.require(account).getId();
        String name = message.name().trim();
        String text = message.message().trim();
        String reference = newReference();
        jdbc.sql("""
                INSERT INTO contact_messages (reference, user_id, name, email, topic, message, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")
                .params(reference, userId, name, email, message.topic().name(), text, now()).update();

        if (operator.email() == null) {
            log.warn("Message {} waits in the database, because CONTACT_EMAIL is not set", reference);
        } else {
            emails.send(operator.email(), "ContactMessage", Map.of("reference", reference,
                    "topic", message.topic().label, "name", name, "replyTo", email, "message", text));
        }
        // Visitors can type any address. Whoever it belongs to must not get many emails, nor text by a stranger.
        if (emails.mayWriteTo(email)) {
            emails.send(email, "ContactReceived", Map.of("reference", reference));
        }
        return reference;
    }

    /** Open ones first, the oldest at the top. Then the last ones that are done. */
    public List<Received> messages() {
        return jdbc.sql("""
                (SELECT reference, user_id, name, email, topic, message, created_at,
                    created_at + INTERVAL 1 MONTH AS answer_by, answer, closed_at
                 FROM contact_messages WHERE closed_at IS NULL ORDER BY created_at, id LIMIT 200)
                UNION ALL
                (SELECT reference, user_id, name, email, topic, message, created_at,
                    created_at + INTERVAL 1 MONTH AS answer_by, answer, closed_at
                 FROM contact_messages WHERE closed_at IS NOT NULL ORDER BY closed_at DESC, id DESC LIMIT 30)""")
                .query(Received.class).list();
    }

    /** Sends the answer to the writer, and closes the message. */
    @Transactional
    public void answer(String reference, String text) {
        Received message = close(reference, text.trim());
        Map<String, Object> data = new HashMap<>(Map.of("reference", reference, "answer", text.trim(),
                "message", message.message()));
        if (operator.email() != null) {
            data.put("replyTo", operator.email());
        }
        emails.send(message.email(), "ContactAnswer", data);
    }

    /** For messages that need no answer, or got one in another way. */
    @Transactional
    public void close(String reference) {
        close(reference, null);
    }

    private Received close(String reference, String answer) {
        // Two people can work on the same message. The writer gets one answer.
        if (jdbc.sql("UPDATE contact_messages SET answer = ?, closed_at = ? WHERE reference = ? AND closed_at IS NULL")
                .params(answer, now(), reference).update() == 0) {
            throw new ConflictException("This message is closed already.");
        }
        return jdbc.sql("""
                SELECT reference, user_id, name, email, topic, message, created_at, created_at AS answer_by, answer,
                    closed_at FROM contact_messages WHERE reference = ?""")
                .param(reference).query(Received.class).single();
    }

    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT3M")
    @Transactional
    public void deleteOld() {
        jdbc.sql("DELETE FROM contact_messages WHERE created_at < ?").param(now().minusYears(1)).update();
    }

    private String newReference() {
        StringBuilder reference = new StringBuilder("TP-");
        for (int i = 0; i < LENGTH; i++) {
            reference.append(SIGNS.charAt(random.nextInt(SIGNS.length())));
        }
        return reference.toString();
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
