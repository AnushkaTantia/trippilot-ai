package com.trippilot.auth.service;

import java.time.Duration;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.trippilot.common.store.SharedStore;
import com.trippilot.events.Outbox;

/** Asks notification-service to send emails that belong to a person and not to a trip. */
@Component
public class AccountEmails {

    private static final Logger log = LoggerFactory.getLogger(AccountEmails.class);
    private static final int PER_HOUR = 5;

    private final Outbox outbox;
    private final SharedStore store;
    private final String webUrl;
    private final boolean writeToLog;

    AccountEmails(Outbox outbox, SharedStore store, @Value("${trippilot.web-url}") String webUrl,
            @Value("${trippilot.log-account-emails}") boolean writeToLog) {
        this.outbox = outbox;
        this.store = store;
        this.webUrl = webUrl;
        this.writeToLog = writeToLog;
    }

    /** Nobody can fill a mailbox with our emails. Counts for unknown addresses too, so it reveals nothing. */
    void checkLimit(String email) {
        if (!mayWriteTo(email)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "We sent several emails to this address already. Look in your spam folder too, or try again in an hour.");
        }
    }

    /** Counts as one email. */
    public boolean mayWriteTo(String email) {
        return store.increment("account-email:" + Tokens.hash(email), Duration.ofHours(1)) <= PER_HOUR;
    }

    void sendCode(String email, String code) {
        send(email, "RegistrationCode", Map.of("code", code));
    }

    void sendAlreadyRegistered(String email) {
        send(email, "AlreadyRegistered", Map.of("link", webUrl + "/forgot-password"));
    }

    /** The token is behind a "#", which browsers do not send to any server. */
    void sendPasswordLink(String email, String token) {
        send(email, "PasswordForgotten", Map.of("link", webUrl + "/reset-password#" + token));
    }

    void sendPasswordChanged(String email) {
        send(email, "PasswordChanged", Map.of("link", webUrl + "/forgot-password"));
    }

    void sendEmailChanged(String oldEmail, String newEmail) {
        send(oldEmail, "EmailChanged", Map.of("email", newEmail));
    }

    void sendAccountDeleted(String email) {
        send(email, "AccountDeleted", Map.of());
    }

    public void send(String email, String type, Map<String, Object> data) {
        outbox.addForPerson(type, email, data);
        if (writeToLog) {
            log.info("Email to {}: {} {}", email, type, data);
        }
    }
}
