package com.trippilot.group;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.trip.service.TripAccess;

/** Comments on a trip and votes on the things in its plan. */
@Service
public class DiscussionService {

    public record Comment(Long id, String author, String text, LocalDateTime createdAt) { }

    public record Votes(Long itemId, int up, int down, int mine) { }

    private final JdbcClient jdbc;
    private final TripAccess access;
    private final Clock clock;

    public DiscussionService(JdbcClient jdbc, TripAccess access, Clock clock) {
        this.jdbc = jdbc;
        this.access = access;
        this.clock = clock;
    }

    public List<Comment> comments(String email, Long tripId) {
        access.requireMember(email, tripId);
        return jdbc.sql("""
                SELECT c.id, COALESCE(p.first_name, u.email) AS author, c.text, c.created_at
                FROM trip_comments c JOIN users u ON u.id = c.user_id
                LEFT JOIN user_profiles p ON p.user_id = u.id
                WHERE c.trip_id = ? ORDER BY c.id DESC LIMIT 100
                """).param(tripId).query(Comment.class).list();
    }

    @Transactional
    public void comment(String email, Long tripId, String text) {
        Long userId = access.requireMember(email, tripId);
        jdbc.sql("INSERT INTO trip_comments (trip_id, user_id, text, created_at) VALUES (?, ?, ?, ?)")
                .params(tripId, userId, text.trim(), LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
                .update();
    }

    public List<Votes> votes(String email, Long tripId) {
        Long userId = access.requireMember(email, tripId);
        return jdbc.sql("""
                SELECT v.itinerary_item_id AS item_id, SUM(v.value = 1) AS up, SUM(v.value = -1) AS down,
                    SUM(CASE WHEN v.user_id = ? THEN v.value ELSE 0 END) AS mine
                FROM item_votes v JOIN itinerary_items i ON i.id = v.itinerary_item_id
                JOIN itinerary_days d ON d.id = i.day_id JOIN itineraries t ON t.id = d.itinerary_id
                WHERE t.trip_id = ? GROUP BY v.itinerary_item_id
                """).params(userId, tripId).query(Votes.class).list();
    }

    /** 1 for, -1 against, 0 to take the vote back. */
    @Transactional
    public void vote(String email, Long tripId, Long itemId, int value) {
        Long userId = access.requireMember(email, tripId);
        int found = jdbc.sql("""
                SELECT COUNT(*) FROM itinerary_items i JOIN itinerary_days d ON d.id = i.day_id
                JOIN itineraries t ON t.id = d.itinerary_id WHERE i.id = ? AND t.trip_id = ?
                """).params(itemId, tripId).query(Integer.class).single();
        if (found == 0) {
            throw new TripNotFoundException("Plan item not found");
        }
        if (value == 0) {
            jdbc.sql("DELETE FROM item_votes WHERE itinerary_item_id = ? AND user_id = ?")
                    .params(itemId, userId).update();
        } else {
            jdbc.sql("""
                    INSERT INTO item_votes (itinerary_item_id, user_id, value) VALUES (?, ?, ?)
                    ON DUPLICATE KEY UPDATE value = ?
                    """).params(itemId, userId, value, value).update();
        }
    }
}
