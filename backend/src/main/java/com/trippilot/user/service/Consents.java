package com.trippilot.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Who agreed to our terms and to how we use data. */
@Service
public class Consents {

    /**
     * The day on which the terms or the privacy policy changed in a way that people must agree to again. The texts are
     * in the web app; POLICIES_VERSION in frontend/src/lib/policies.ts must be the same.
     */
    public static final String VERSION = "2026-12-31";

    private final JdbcClient jdbc;
    private final Clock clock;

    Consents(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Nobody can agree to a text that was not on their screen. */
    public void requireCurrent(String version) {
        if (!VERSION.equals(version)) {
            throw new IllegalArgumentException(
                    "Our terms have changed. Please load this page again, read them and agree to them.");
        }
    }

    public void agree(Long userId, String version) {
        requireCurrent(version);
        save(userId, version, LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
    }

    public void save(Long userId, String version, LocalDateTime agreedAt) {
        jdbc.sql("INSERT IGNORE INTO consents (user_id, version, agreed_at) VALUES (?, ?, ?)")
                .params(userId, version, agreedAt).update();
    }

    public boolean isCurrent(Long userId) {
        return jdbc.sql("SELECT COUNT(*) FROM consents WHERE user_id = ? AND version = ?")
                .params(userId, VERSION).query(Integer.class).single() > 0;
    }
}
