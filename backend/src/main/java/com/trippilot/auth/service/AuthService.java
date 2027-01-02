package com.trippilot.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.trippilot.auth.dto.AuthRequests;
import com.trippilot.auth.dto.LoginResponse;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.InvalidCredentialsException;
import com.trippilot.events.Outbox;
import com.trippilot.user.entity.User;
import com.trippilot.user.entity.UserProfile;
import com.trippilot.user.repository.UserProfileRepository;
import com.trippilot.user.repository.UserRepository;
import com.trippilot.user.service.Admins;
import com.trippilot.user.service.Consents;

/**
 * Accounts and signing in. The answers never tell whether an address has an account; only its mailbox gets to know.
 */
@Service
public class AuthService {

    static final Duration CODE_WORKS = Duration.ofMinutes(30);
    static final Duration LINK_WORKS = Duration.ofMinutes(30);
    private static final int GUESSES = 5;
    static final String WRONG_CODE =
            "That code is not right, or it is too old. Check the newest email, or ask for a new code.";

    /** @param session holds the secret for the browser's cookie */
    public record SignedIn(LoginResponse response, LoginSessions.Session session) { }

    private record Registration(String email, String passwordHash, String firstName, String lastName,
            String codeHash, String policiesVersion, LocalDateTime agreedAt) { }

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final LoginSessions sessions;
    private final AccountEmails emails;
    private final Consents consents;
    private final Admins admins;
    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final long jwtExpiration;
    private final String nobodysPassword;

    public AuthService(UserRepository users, UserProfileRepository profiles, PasswordEncoder passwords,
            JwtService jwt, LoginSessions sessions, AccountEmails emails, Consents consents,
            Admins admins, JdbcClient jdbc, TransactionTemplate transaction, Clock clock,
            @Value("${jwt.expiration}") long jwtExpiration) {
        this.users = users;
        this.profiles = profiles;
        this.passwords = passwords;
        this.jwt = jwt;
        this.sessions = sessions;
        this.emails = emails;
        this.consents = consents;
        this.admins = admins;
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.clock = clock;
        this.jwtExpiration = jwtExpiration;
        this.nobodysPassword = passwords.encode(Tokens.random());
    }

    // ---------------- A new account ----------------

    /** The account is created by {@link #confirm}. Until then the name and password only wait here. */
    @Transactional
    public String register(AuthRequests.Register request) {
        consents.requireCurrent(request.policiesVersion());
        String email = normalize(request.email());
        emails.checkLimit(email);
        String id = UUID.randomUUID().toString();
        String code = Tokens.code();
        String lastName = request.lastName() == null ? null : request.lastName().trim();
        jdbc.sql("""
                INSERT INTO registrations (id, email, password_hash, first_name, last_name, code_hash,
                    policies_version, agreed_at, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(id, email, passwords.encode(request.password()), request.firstName().trim(), lastName,
                        passwords.encode(code), request.policiesVersion(), now(), now().plus(CODE_WORKS)).update();
        tellMailbox(email, code);
        return id;
    }

    @Transactional
    public void sendNewCode(String registrationId) {
        Optional<String> email = jdbc.sql("SELECT email FROM registrations WHERE id = ? AND expires_at > ?")
                .params(registrationId, now()).query(String.class).optional();
        if (email.isEmpty()) {
            throw new IllegalArgumentException("This took too long. Please fill in the form again.");
        }
        emails.checkLimit(email.get());
        String code = Tokens.code();
        jdbc.sql("UPDATE registrations SET code_hash = ?, attempts = 0, expires_at = ? WHERE id = ?")
                .params(passwords.encode(code), now().plus(CODE_WORKS), registrationId).update();
        tellMailbox(email.get(), code);
    }

    private void tellMailbox(String email, String code) {
        if (users.existsByEmail(email)) {
            emails.sendAlreadyRegistered(email);
        } else {
            emails.sendCode(email, code);
        }
    }

    public SignedIn confirm(String registrationId, String code, boolean remember, String userAgent) {
        // Counted before looking, and outside the transaction below, so that every guess counts.
        int counted = jdbc.sql("""
                UPDATE registrations SET attempts = attempts + 1
                WHERE id = ? AND attempts < ? AND expires_at > ?""")
                .params(registrationId, GUESSES, now()).update();
        Registration registration = counted == 0 ? null : jdbc.sql("""
                SELECT email, password_hash, first_name, last_name, code_hash, policies_version, agreed_at
                FROM registrations WHERE id = ?""")
                .param(registrationId).query(Registration.class).optional().orElse(null);
        if (registration == null || !passwords.matches(digits(code), registration.codeHash())) {
            throw new IllegalArgumentException(WRONG_CODE);
        }
        return transaction.execute(status -> {
            // Whoever deletes the row creates the account, also when the button was pressed twice.
            if (jdbc.sql("DELETE FROM registrations WHERE id = ?").param(registrationId).update() == 0) {
                throw new IllegalArgumentException(WRONG_CODE);
            }
            if (users.existsByEmail(registration.email())) {
                throw new ConflictException("You already have an account. Please sign in.");
            }
            return signIn(create(registration), remember, userAgent);
        });
    }

    private User create(Registration registration) {
        User user = new User();
        user.setEmail(registration.email());
        user.setPasswordHash(registration.passwordHash());
        user.setEmailVerified(true);
        User saved = users.save(user);

        UserProfile profile = new UserProfile();
        profile.setUserId(saved.getId());
        profile.setFirstName(registration.firstName());
        profile.setLastName(registration.lastName());
        profiles.save(profile);
        if (registration.policiesVersion() != null) {
            users.flush();
            consents.save(saved.getId(), registration.policiesVersion(), registration.agreedAt());
        }
        return saved;
    }

    // ---------------- Signing in ----------------

    public SignedIn login(AuthRequests.Login request, String userAgent) {
        Optional<User> user = users.findByEmail(normalize(request.email()));
        // Unknown addresses take as long as wrong passwords.
        boolean matches = passwords.matches(request.password(),
                user.map(User::getPasswordHash).orElse(nobodysPassword));
        // Only whoever knows the password gets to know this.
        if (matches && user.map(User::getStatus).filter(User.BLOCKED::equals).isPresent()) {
            throw new InvalidCredentialsException(
                    "This account is blocked. The reason is in the email that we sent you. Write to us if it is a mistake.");
        }
        if (user.isEmpty() || !matches || !isActive(user.get())) {
            throw new InvalidCredentialsException("Email or password is not right.");
        }
        return signIn(user.get(), Boolean.TRUE.equals(request.remember()), userAgent);
    }

    /** A new access token for a browser that is still signed in. */
    public SignedIn refresh(String token) {
        return sessions.renew(token)
                .flatMap(session -> users.findById(session.userId()).filter(AuthService::isActive)
                        .map(user -> new SignedIn(answer(user, session), session)))
                .orElseThrow(() -> new InvalidCredentialsException("Please sign in again."));
    }

    private SignedIn signIn(User user, boolean remember, String userAgent) {
        LoginSessions.Session session = sessions.start(user.getId(), remember, userAgent);
        return new SignedIn(answer(user, session), session);
    }

    private LoginResponse answer(User user, LoginSessions.Session session) {
        String role = admins.roleOf(user.getEmail());
        return new LoginResponse(jwt.generateToken(user.getId(), user.getEmail(), role, session.id()),
                "Bearer", jwtExpiration / 1000, user.getId(), user.getEmail(), role);
    }

    private static boolean isActive(User user) {
        return User.ACTIVE.equals(user.getStatus());
    }

    // ---------------- A forgotten password ----------------

    @Transactional
    public void forgotPassword(String address) {
        String email = normalize(address);
        emails.checkLimit(email);
        users.findByEmail(email).filter(AuthService::isActive).ifPresent(user -> {
            String token = Tokens.random();
            jdbc.sql("INSERT INTO password_resets (token_hash, user_id, expires_at) VALUES (?, ?, ?)")
                    .params(Tokens.hash(token), user.getId(), now().plus(LINK_WORKS)).update();
            emails.sendPasswordLink(email, token);
        });
    }

    /** Ends every login, because somebody else may know the old password. Then signs in here. */
    @Transactional
    public SignedIn resetPassword(AuthRequests.NewPassword request, String userAgent) {
        User user = jdbc.sql("SELECT user_id FROM password_resets WHERE token_hash = ? AND expires_at > ? FOR UPDATE")
                .params(Tokens.hash(request.token()), now()).query(Long.class).optional()
                .flatMap(users::findById).filter(AuthService::isActive)
                .orElseThrow(() -> new IllegalArgumentException(
                        "This link is too old, or it was used already. Please ask for a new one."));
        jdbc.sql("DELETE FROM password_resets WHERE user_id = ?").param(user.getId()).update();
        user.setPasswordHash(passwords.encode(request.password()));
        // The link reached this mailbox.
        user.setEmailVerified(true);
        sessions.endAll(user.getId());
        emails.sendPasswordChanged(user.getEmail());
        return signIn(user, true, userAgent);
    }

    // ---------------- Housekeeping ----------------

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT2M")
    @Transactional
    public void deleteExpired() {
        for (String table : new String[] {"registrations", "password_resets", "email_changes",
                "login_sessions"}) {
            jdbc.sql("DELETE FROM " + table + " WHERE expires_at < ?").param(now()).update();
        }
        // Old events are only useful for finding mistakes, and they contain names and addresses.
        jdbc.sql("DELETE FROM outbox_events WHERE published_at < CURRENT_TIMESTAMP - INTERVAL 7 DAY").update();
        // Only there when Kafka is switched off or was down for long. The codes no longer work.
        jdbc.sql("DELETE FROM outbox_events WHERE topic = ? AND created_at < CURRENT_TIMESTAMP - INTERVAL 1 DAY")
                .param(Outbox.ACCOUNT_TOPIC).update();
    }

    /** People type "123 456" too. */
    static String digits(String code) {
        return code.replaceAll("\\s", "");
    }

    static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
