package com.trippilot.papers;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.trip.service.TripAccess;

/**
 * Tickets and vouchers, as people got them from the booking websites. Everybody on the trip can open them, because any
 * of them may have to show one at the door. In the database, so that they are part of the backup and go with the trip.
 */
@Service
public class TripFileService {

    static final int MAX_BYTES = 5 * 1024 * 1024;
    static final int MAX_FILES = 40;
    /** For one person, on all trips together */
    private static final long MAX_BYTES_PER_PERSON = 200L * 1024 * 1024;
    private static final int MAX_NAME = 100;

    /** @param bookingId the booking on the trip's list, or null */
    public record TripFile(Long id, Long bookingId, String name, String contentType, int size, String addedBy,
            boolean mine, LocalDateTime createdAt) { }

    public record Content(String name, String contentType, byte[] bytes) { }

    private final JdbcClient jdbc;
    private final TripAccess access;
    private final Clock clock;

    TripFileService(JdbcClient jdbc, TripAccess access, Clock clock) {
        this.jdbc = jdbc;
        this.access = access;
        this.clock = clock;
    }

    public List<TripFile> list(String email, Long tripId) {
        Long userId = access.requireMember(email, tripId);
        return jdbc.sql("""
                SELECT f.id, f.own_booking_id AS booking_id, f.name, f.content_type, f.size,
                    COALESCE(p.first_name, u.email) AS added_by, f.user_id = :user AS mine, f.created_at
                FROM trip_files f JOIN users u ON u.id = f.user_id
                LEFT JOIN user_profiles p ON p.user_id = u.id WHERE f.trip_id = :trip ORDER BY f.id
                """).param("user", userId).param("trip", tripId).query(TripFile.class).list();
    }

    public Content open(String email, Long tripId, Long fileId) {
        access.requireMember(email, tripId);
        return jdbc.sql("SELECT name, content_type, content AS bytes FROM trip_files WHERE id = ? AND trip_id = ?")
                .params(fileId, tripId).query((row, number) -> new Content(row.getString("name"),
                        row.getString("content_type"), row.getBytes("bytes"))).optional()
                .orElseThrow(() -> new TripNotFoundException("This file is no longer there."));
    }

    /** Also for people who may only look at the trip, because everybody has a ticket. */
    @Transactional
    public Long add(String email, Long tripId, Long bookingId, String name, byte[] content) {
        Long userId = access.requireMember(email, tripId);
        FileKind kind = FileKind.of(content).orElseThrow(() -> new IllegalArgumentException(
                "TripPilot can keep PDF files and photos (JPG, PNG, WebP). Take a screenshot of anything else."));
        if (content.length > MAX_BYTES) {
            throw new IllegalArgumentException("This file is too big. It can have 5 MB at most.");
        }
        // Two people may add files at the same moment.
        jdbc.sql("SELECT id FROM trips WHERE id = ? FOR UPDATE").param(tripId).query(Long.class).single();
        if (count("SELECT COUNT(*) FROM trip_files WHERE trip_id = ?", tripId) >= MAX_FILES) {
            throw new ConflictException("A trip can have " + MAX_FILES + " files. Delete some that you do not need.");
        }
        if (count("SELECT COALESCE(SUM(size), 0) FROM trip_files WHERE user_id = ?", userId) + content.length
                > MAX_BYTES_PER_PERSON) {
            throw new ConflictException("Your space for files is full. Delete some from older trips.");
        }
        if (bookingId != null && count("SELECT COUNT(*) FROM own_bookings WHERE id = ? AND trip_id = ?",
                bookingId, tripId) == 0) {
            throw new TripNotFoundException("This booking is no longer on the list. Reload the page.");
        }
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.sql("""
                INSERT INTO trip_files (trip_id, user_id, own_booking_id, name, content_type, size, content, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """).params(tripId, userId, bookingId, cleaned(name, kind), kind.contentType(), content.length, content,
                        LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)).update(key);
        return key.getKeyAs(java.math.BigInteger.class).longValue();
    }

    /** You can delete what you added; the owner can delete anything. */
    @Transactional
    public void delete(String email, Long tripId, Long fileId) {
        Long userId = access.requireMember(email, tripId);
        Long addedBy = jdbc.sql("SELECT user_id FROM trip_files WHERE id = ? AND trip_id = ?")
                .params(fileId, tripId).query(Long.class).optional()
                .orElseThrow(() -> new TripNotFoundException("This file is no longer there."));
        if (!addedBy.equals(userId)) {
            access.requireOwner(email, tripId);
        }
        jdbc.sql("DELETE FROM trip_files WHERE id = ?").param(fileId).update();
    }

    private long count(String sql, Object... values) {
        return jdbc.sql(sql).params(values).query(Long.class).single();
    }

    /** Some browsers send a whole path, and the ending must fit what is really in the file. */
    private static String cleaned(String name, FileKind kind) {
        String last = name == null ? "" : name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                .replaceAll("[\\p{Cntrl}\\p{Cf}\"<>:|?*]", "").strip();
        String base = last.contains(".") ? last.substring(0, last.lastIndexOf('.')).strip() : last;
        String ending = "." + kind.ending();
        if (base.isEmpty()) {
            base = "Ticket";
        }
        return base.substring(0, Math.min(base.length(), MAX_NAME - ending.length())) + ending;
    }
}
