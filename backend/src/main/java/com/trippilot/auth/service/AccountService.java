package com.trippilot.auth.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.trippilot.auth.dto.AuthRequests;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.group.LeavingTrips;
import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserRepository;
import com.trippilot.user.service.CurrentUser;

/** What people change about their own account. Everything here asks for the password again. */
@Service
public class AccountService {

    private static final int GUESSES = 5;

    private record EmailChange(String email, String codeHash) { }

    private final CurrentUser currentUser;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final LoginSessions sessions;
    private final AccountEmails emails;
    private final LeavingTrips trips;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final Clock clock;

    AccountService(CurrentUser currentUser, UserRepository users, PasswordEncoder passwords, LoginSessions sessions,
            AccountEmails emails, LeavingTrips trips, JdbcClient jdbc, TransactionTemplate transaction, Clock clock) {
        this.currentUser = currentUser;
        this.users = users;
        this.passwords = passwords;
        this.sessions = sessions;
        this.emails = emails;
        this.trips = trips;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** Signs out everywhere else, because somebody else may know the old password. */
    @Transactional
    public void changePassword(String email, Long session, AuthRequests.ChangePassword request) {
        User user = require(email, request.current());
        user.setPasswordHash(passwords.encode(request.password()));
        sessions.endOthers(user.getId(), session);
        forgetPasswordLinks(user);
        emails.sendPasswordChanged(user.getEmail());
    }

    /** Only the mailbox learns whether the address has an account already. */
    @Transactional
    public void askForEmail(String email, AuthRequests.ChangeEmail request) {
        User user = require(email, request.password());
        String wanted = AuthService.normalize(request.email());
        if (wanted.equals(user.getEmail())) {
            throw new IllegalArgumentException("That is your address already.");
        }
        emails.checkLimit(wanted);
        String code = Tokens.code();
        jdbc.sql("DELETE FROM email_changes WHERE user_id = ?").param(user.getId()).update();
        jdbc.sql("INSERT INTO email_changes (user_id, email, code_hash, expires_at) VALUES (?, ?, ?, ?)")
                .params(user.getId(), wanted, passwords.encode(code), now().plus(AuthService.CODE_WORKS)).update();
        if (users.existsByEmail(wanted)) {
            emails.sendAlreadyRegistered(wanted);
        } else {
            emails.sendCode(wanted, code);
        }
    }

    public void confirmEmail(String email, String code) {
        Long userId = currentUser.require(email).getId();
        // Counted outside the transaction below, so that every guess counts.
        int counted = jdbc.sql("""
                UPDATE email_changes SET attempts = attempts + 1
                WHERE user_id = ? AND attempts < ? AND expires_at > ?""").params(userId, GUESSES, now()).update();
        EmailChange change = counted == 0 ? null
                : jdbc.sql("SELECT email, code_hash FROM email_changes WHERE user_id = ?").param(userId)
                        .query(EmailChange.class).optional().orElse(null);
        if (change == null || !passwords.matches(AuthService.digits(code), change.codeHash())) {
            throw new IllegalArgumentException(AuthService.WRONG_CODE);
        }
        transaction.executeWithoutResult(status -> {
            if (users.existsByEmail(change.email())) {
                throw new ConflictException("Another account uses this address now.");
            }
            User user = users.findById(userId).orElseThrow();
            user.setEmail(change.email());
            user.setEmailVerified(true);
            jdbc.sql("DELETE FROM email_changes WHERE user_id = ?").param(userId).update();
            // Links in the old mailbox must not open the account.
            forgetPasswordLinks(user);
            emails.sendEmailChanged(email, change.email());
        });
    }

    /**
     * Deletes everything about a person, except what others still need: trips they share go to somebody else, and
     * shared costs and payment records stay without a name.
     */
    @Transactional
    public void delete(String email, String password) {
        User user = require(email, password);
        Long id = user.getId();
        trips.leaveAll(user);
        // Trips are deleted by Hibernate, which would otherwise wait until the end.
        users.flush();
        jdbc.sql("DELETE FROM registrations WHERE email = ?").param(email).update();
        jdbc.sql("DELETE FROM outbox_events WHERE published_at IS NOT NULL AND JSON_SEARCH(payload, 'one', ?) IS NOT NULL")
                .param(email).update();
        if (isNeededByOthers(id)) {
            keepWithoutName(id);
        } else {
            jdbc.sql("DELETE FROM users WHERE id = ?").param(id).update();
        }
        emails.sendAccountDeleted(email);
    }

    private boolean isNeededByOthers(Long id) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM trip_expenses WHERE paid_by = :id)
                    OR EXISTS (SELECT 1 FROM expense_shares WHERE user_id = :id)
                    OR EXISTS (SELECT 1 FROM own_bookings WHERE booked_by = :id)
                    OR EXISTS (SELECT 1 FROM checkouts WHERE user_id = :id AND payment_id IS NOT NULL)""")
                .param("id", id).query(Boolean.class).single();
    }

    private void keepWithoutName(Long id) {
        for (String table : new String[] {"planning_sessions", "ai_usage", "user_preferences", "login_sessions",
                "password_resets", "email_changes", "consents", "contact_messages",
                "travellers"}) {
            jdbc.sql("DELETE FROM " + table + " WHERE user_id = ?").param(id).update();
        }
        jdbc.sql("""
                UPDATE user_profiles SET first_name = 'Former member', last_name = NULL, phone = NULL, bio = NULL,
                    profile_image_url = NULL WHERE user_id = ?""").param(id).update();
        jdbc.sql("""
                UPDATE users SET email = ?, password_hash = ?, status = 'DELETED', email_verified = FALSE
                WHERE id = ?""")
                .params("deleted-" + id + "@trippilot.invalid", passwords.encode(Tokens.random()), id).update();
    }

    private void forgetPasswordLinks(User user) {
        jdbc.sql("DELETE FROM password_resets WHERE user_id = ?").param(user.getId()).update();
    }

    /** For steps that should not happen on a computer that somebody left open. */
    public void requirePassword(String email, String password) {
        require(email, password);
    }

    /** Not "401", which would mean that the login has ended. */
    private User require(String email, String password) {
        User user = currentUser.require(email);
        if (!passwords.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("That is not your password.");
        }
        return user;
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
