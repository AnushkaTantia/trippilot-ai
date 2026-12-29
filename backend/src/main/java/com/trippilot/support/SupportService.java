package com.trippilot.support;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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
