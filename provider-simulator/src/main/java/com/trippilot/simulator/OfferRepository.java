package com.trippilot.simulator;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
class OfferRepository {

    private final JdbcTemplate jdbc;
    private final JsonMapper json;

    OfferRepository(JdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    List<Offer> saveAll(List<Offer> offers) {
        jdbc.batchUpdate("""
                INSERT INTO sim_offers
                    (id, type, provider, title, price, currency, details, expires_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, offers, 50, (statement, offer) -> {
            statement.setString(1, offer.id());
            statement.setString(2, offer.type().name());
            statement.setString(3, offer.provider());
            statement.setString(4, offer.title());
            statement.setBigDecimal(5, offer.price());
            statement.setString(6, offer.currency());
            statement.setString(7, json.writeValueAsString(offer.details()));
            statement.setTimestamp(8, Timestamp.from(offer.expiresAt()));
        });
        return offers;
    }

    Optional<Offer> find(String id) {
        return jdbc.query("SELECT * FROM sim_offers WHERE id = ?", (row, index) -> new Offer(
                row.getString("id"),
                OfferType.valueOf(row.getString("type")),
                row.getString("provider"),
                row.getString("title"),
                row.getBigDecimal("price"),
                row.getString("currency"),
                row.getTimestamp("expires_at").toInstant(),
                json.readValue(row.getString("details"),
                        new TypeReference<Map<String, Object>>() { })), id)
                .stream().findFirst();
    }

    int deleteExpiredBefore(Instant cutoff) {
        return jdbc.update("DELETE FROM sim_offers WHERE expires_at < ?", Timestamp.from(cutoff));
    }
}
