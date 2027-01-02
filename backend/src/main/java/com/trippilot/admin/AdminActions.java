package com.trippilot.admin;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.auth.service.AccountEmails;
import com.trippilot.auth.service.AccountService;
import com.trippilot.auth.service.LoginSessions;
import com.trippilot.booking.CheckoutService;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.user.entity.User;
import com.trippilot.user.repository.UserRepository;
import com.trippilot.user.service.Admins;
import com.trippilot.user.service.CurrentUser;

/** What admins can do for, or about, other people. Every step asks for the password again and is written down. */
@Service
class AdminActions {

    private static final Logger log = LoggerFactory.getLogger(AdminActions.class);

    enum Action { LOOKED, BLOCKED, UNBLOCKED, SIGNED_OUT, PAID_BACK, CANCELLED }

    private final JdbcClient jdbc;
    private final UserRepository users;
    private final CurrentUser currentUser;
    private final Admins admins;
    private final AccountService accounts;
    private final LoginSessions sessions;
    private final AccountEmails emails;
    private final CheckoutService checkouts;
    private final Clock clock;

    AdminActions(JdbcClient jdbc, UserRepository users, CurrentUser currentUser, Admins admins,
            AccountService accounts, LoginSessions sessions, AccountEmails emails, CheckoutService checkouts,
            Clock clock) {
        this.jdbc = jdbc;
        this.users = users;
        this.currentUser = currentUser;
        this.admins = admins;
        this.accounts = accounts;
        this.sessions = sessions;
        this.emails = emails;
        this.checkouts = checkouts;
        this.clock = clock;
    }

    /** Opening somebody's page is written down too, once an hour, so that nobody looks without a reason. */
    @Transactional
    public void looked(String admin, Long userId) {
        if (jdbc.sql("""
                SELECT COUNT(*) FROM admin_actions WHERE admin_id = ? AND user_id = ? AND action = ? AND created_at > ?""")
                .params(currentUser.require(admin).getId(), userId, Action.LOOKED.name(), now().minusHours(1))
                .query(Integer.class).single() == 0) {
            write(admin, Action.LOOKED, userId, null, null, null);
        }
    }

    /** Signs out everywhere at once. The person gets the reason by email. */
    @Transactional
    public void block(String admin, Long userId, String reason, String password) {
        accounts.requirePassword(admin, password);
        User user = require(userId);
        if (admins.isAdmin(user.getEmail())) {
            throw new ConflictException("This is an admin. Take the address out of the setting ADMIN_EMAILS first.");
        }
        change(user, User.ACTIVE, User.BLOCKED);
        sessions.endAll(userId);
        emails.send(user.getEmail(), "AccountBlocked", Map.of("reason", reason.trim()));
        write(admin, Action.BLOCKED, userId, null, null, reason);
    }

    @Transactional
    public void unblock(String admin, Long userId, String reason, String password) {
        accounts.requirePassword(admin, password);
        User user = require(userId);
        change(user, User.BLOCKED, User.ACTIVE);
        emails.send(user.getEmail(), "AccountUnblocked", Map.of());
        write(admin, Action.UNBLOCKED, userId, null, null, reason);
    }

    /** For people who lost a phone and cannot do it themselves. */
    @Transactional
    public void signOut(String admin, Long userId, String reason, String password) {
        accounts.requirePassword(admin, password);
        require(userId);
        sessions.endAll(userId);
        write(admin, Action.SIGNED_OUT, userId, null, null, reason);
    }

    @Transactional
    public void payBack(String admin, Long checkoutId, BigDecimal amount, String reason, String password) {
        accounts.requirePassword(admin, password);
        checkouts.payBack(checkoutId, amount);
        write(admin, Action.PAID_BACK, payer(checkoutId), checkoutId, amount, reason);
    }

    @Transactional
    public void cancel(String admin, Long checkoutId, String reason, String password) {
        accounts.requirePassword(admin, password);
        checkouts.cancelWithoutCharge(checkoutId);
        write(admin, Action.CANCELLED, payer(checkoutId), checkoutId, null, reason);
    }

    private User require(Long userId) {
        return users.findById(userId).orElseThrow(() -> new TripNotFoundException("There is no such account"));
    }

    private static void change(User user, String from, String to) {
        if (!from.equals(user.getStatus())) {
            throw new ConflictException("The account has changed. Please load the page again.");
        }
        user.setStatus(to);
    }

    private Long payer(Long checkoutId) {
        return jdbc.sql("SELECT user_id FROM checkouts WHERE id = ?").param(checkoutId).query(Long.class).single();
    }

    private void write(String admin, Action action, Long userId, Long checkoutId, BigDecimal amount, String reason) {
        Long adminId = currentUser.require(admin).getId();
        jdbc.sql("""
                INSERT INTO admin_actions (admin_id, action, user_id, checkout_id, amount, reason, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")
                .params(adminId, action.name(), userId, checkoutId, amount, reason == null ? null : reason.trim(),
                        now()).update();
        log.info("Admin {}: {} user {} payment {}", adminId, action, userId, checkoutId);
    }

    /** Payments stay on record. Everything else is forgotten after a year. */
    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT6M")
    @Transactional
    public void deleteOld() {
        jdbc.sql("DELETE FROM admin_actions WHERE checkout_id IS NULL AND created_at < ?")
                .param(now().minusYears(1)).update();
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
