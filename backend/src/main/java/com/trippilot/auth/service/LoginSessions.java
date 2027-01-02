package com.trippilot.auth.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.Hmac;

/**
 * Keeps people signed in. A browser holds one secret token and exchanges it for a new one each time it needs
 * a new access token. An old token that turns up later was copied, so that login ends for everybody who has it.
 */
@Service
public class LoginSessions {

    /** Counted from the last visit */
    public static final Duration REMEMBERED = Duration.ofDays(60);
    static final Duration UNTIL_BROWSER_CLOSES = Duration.ofDays(1);
    /** Two tabs can ask at the same moment, and an answer can get lost on the way. */
    static final Duration OLD_TOKEN_WORKS = Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(LoginSessions.class);

    /** @param token goes to the browser and is not stored */
    public record Session(Long id, Long userId, String token, boolean remember) { }

    public record Device(Long id, String name, Instant lastUsedAt, boolean current) { }

    private record Row(Long id, Long userId, String tokenHash, LocalDateTime renewedAt, boolean remember,
            LocalDateTime expiresAt) { }

    private record DeviceRow(Long id, String device, LocalDateTime renewedAt) { }

    private final JdbcClient jdbc;
    private final Clock clock;
    private final String secret;

    LoginSessions(JdbcClient jdbc, Clock clock, @Value("${jwt.secret}") String secret) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.secret = secret;
    }

    Session start(Long userId, boolean remember, String userAgent) {
        String token = Tokens.random();
        String hash = Tokens.hash(token);
        jdbc.sql("""
                INSERT INTO login_sessions (user_id, token_hash, renewed_at, remember, device, expires_at)
                VALUES (?, ?, ?, ?, ?, ?)""")
                .params(userId, hash, now(), remember, DeviceName.of(userAgent), expiry(remember)).update();
        Long id = jdbc.sql("SELECT id FROM login_sessions WHERE token_hash = ?").param(hash)
                .query(Long.class).single();
        return new Session(id, userId, token, remember);
    }

    /** Empty when the token is unknown, too old, or a copy. */
    @Transactional
    public Optional<Session> renew(String token) {
        String hash = Tokens.hash(token);
        // Found without a lock first: the hashes may change while we wait for another tab.
        Optional<Row> found = jdbc.sql("SELECT id FROM login_sessions WHERE token_hash = ? OR previous_hash = ?")
                .params(hash, hash).query(Long.class).optional()
                .flatMap(id -> jdbc.sql("""
                        SELECT id, user_id, token_hash, renewed_at, remember, expires_at
                        FROM login_sessions WHERE id = ? FOR UPDATE""").param(id).query(Row.class).optional());
        if (found.isEmpty() || !found.get().expiresAt().isAfter(now())) {
            return Optional.empty();
        }
        Row row = found.get();
        // Always the same follower for the same token, so that two tabs get the same one.
        String next = Hmac.sign(token.getBytes(StandardCharsets.UTF_8), secret);
        String nextHash = Tokens.hash(next);
        if (row.tokenHash().equals(hash)) {
            jdbc.sql("""
                    UPDATE login_sessions SET token_hash = ?, previous_hash = ?, renewed_at = ?, expires_at = ?
                    WHERE id = ?""").params(nextHash, hash, now(), expiry(row.remember()), row.id()).update();
        } else if (!row.tokenHash().equals(nextHash) || row.renewedAt().plus(OLD_TOKEN_WORKS).isBefore(now())) {
            log.warn("Login {} of user {} was used with an old token and is ended", row.id(), row.userId());
            jdbc.sql("DELETE FROM login_sessions WHERE id = ?").param(row.id()).update();
            return Optional.empty();
        }
        return Optional.of(new Session(row.id(), row.userId(), next, row.remember()));
    }

    /** Signing out. An unknown token is fine: then nobody is signed in with it. */
    @Transactional
    public void end(String token) {
        String hash = Tokens.hash(token);
        jdbc.sql("DELETE FROM login_sessions WHERE token_hash = ? OR previous_hash = ?").params(hash, hash).update();
    }

    @Transactional
    public void end(String email, Long id) {
        jdbc.sql("DELETE s FROM login_sessions s JOIN users u ON u.id = s.user_id WHERE u.email = ? AND s.id = ?")
                .params(email, id).update();
    }

    @Transactional
    public void endOthers(String email, Long current) {
        jdbc.sql("DELETE s FROM login_sessions s JOIN users u ON u.id = s.user_id WHERE u.email = ? AND s.id <> ?")
                .params(email, current).update();
    }

    void endOthers(Long userId, Long current) {
        jdbc.sql("DELETE FROM login_sessions WHERE user_id = ? AND id <> ?").params(userId, current).update();
    }

    /** Whether an access token still counts. After a change of the email address, its owner needs a new one. */
    public boolean isOpen(Long id, String email) {
        return id != null && jdbc.sql("""
                SELECT COUNT(*) FROM login_sessions s JOIN users u ON u.id = s.user_id
                WHERE s.id = ? AND u.email = ?""").params(id, email).query(Integer.class).single() > 0;
    }

    public void endAll(Long userId) {
        jdbc.sql("DELETE FROM login_sessions WHERE user_id = ?").param(userId).update();
    }

    public List<Device> devices(String email, Long current) {
        return jdbc.sql("""
                SELECT s.id, s.device, s.renewed_at FROM login_sessions s JOIN users u ON u.id = s.user_id
                WHERE u.email = ? AND s.expires_at > ? ORDER BY s.id = ? DESC, s.renewed_at DESC""")
                .params(email, now(), current).query(DeviceRow.class).list().stream()
                .map(row -> new Device(row.id(), row.device(), row.renewedAt().toInstant(ZoneOffset.UTC),
                        row.id().equals(current)))
                .toList();
    }

    private LocalDateTime expiry(boolean remember) {
        return now().plus(remember ? REMEMBERED : UNTIL_BROWSER_CLOSES);
    }

    /** Whole seconds, like the database stores them */
    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
    }
}
