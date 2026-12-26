package com.trippilot.disruption;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.booking.BookedTrip;
import com.trippilot.booking.Booking;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.disruption.DelayPlanner.Action;
import com.trippilot.disruption.DelayPlanner.Change;
import com.trippilot.disruption.DelayPlanner.Entry;
import com.trippilot.events.Outbox;
import com.trippilot.travel.OfferType;
import com.trippilot.trip.service.TripAccess;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The trip manager: hears about delays, suggests a new plan, and carries it out once approved. */
@Service
public class DisruptionService {

    public record Disruption(Long id, String status, String summary, List<Change> changes) { }

    private record Row(Long id, Long tripId, String status, String summary, String changes) { }

    private record PlanItem(Long id, String title, LocalDate day, LocalTime startTime) { }

    private static final Logger log = LoggerFactory.getLogger(DisruptionService.class);
    private static final int IGNORED_DELAY_MINUTES = 15;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);
    private static final String LATEST_ITEMS = """
            FROM itinerary_items i JOIN itinerary_days d ON d.id = i.day_id
            WHERE d.itinerary_id = (SELECT t.id FROM itineraries t WHERE t.trip_id = ?
                                    ORDER BY t.version DESC LIMIT 1)
            """;

    private final JdbcClient jdbc;
    private final BookedTrip booked;
    private final TripAccess access;
    private final Outbox outbox;
    private final JsonMapper json;
    private final Clock clock;

    public DisruptionService(JdbcClient jdbc, BookedTrip booked, TripAccess access, Outbox outbox,
            JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.booked = booked;
        this.access = access;
        this.outbox = outbox;
        this.json = json;
        this.clock = clock;
    }

    /** The delay counts from the timetable, so a newer message replaces an older one. */
    @Transactional
    public void delayed(String eventId, String reference, int delayMinutes) {
        boolean seen = jdbc.sql("SELECT COUNT(*) FROM trip_disruptions WHERE event_id = ?").param(eventId)
                .query(Integer.class).single() > 0;
        Optional<Long> trip = booked.tripOf(reference);
        if (seen || trip.isEmpty() || delayMinutes < IGNORED_DELAY_MINUTES) {
            log.info("Nothing to do for delay {} of booking {}", eventId, reference);
            return;
        }
        Long tripId = trip.get();
        List<Booking> bookings = booked.bookedWith(reference);
        Booking late = bookings.stream().filter(booking -> reference.equals(booking.getProviderReference()))
                .findFirst().orElseThrow();
        boolean journey = late.getType() == OfferType.FLIGHT || late.getType() == OfferType.TRAIN;
        LocalDateTime arrival = journey ? arrival(late) : late.getStartsAt();
        List<Change> changes = journey
                ? DelayPlanner.plan(arrival, delayMinutes, entries(tripId, bookings)) : List.of();

        String summary = "%s is %d minutes late%s.".formatted(late.getTitle(), delayMinutes, journey
                ? " and now arrives " + WHEN.format(arrival.plusMinutes(delayMinutes)) : "");
        jdbc.sql("UPDATE trip_disruptions SET status = 'REPLACED' WHERE booking_id = ? AND status = 'PROPOSED'")
                .param(late.getId()).update();
        jdbc.sql("""
                INSERT INTO trip_disruptions (trip_id, booking_id, event_id, status, summary, changes, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """).params(tripId, late.getId(), eventId, changes.isEmpty() ? "INFO" : "PROPOSED", summary,
                        json.writeValueAsString(changes),
                        LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)).update();
        outbox.add(Outbox.TRIP_TOPIC, "DisruptionDetected", tripId, Map.of("summary", summary));
    }

    private LocalDateTime arrival(Booking journey) {
        String details = jdbc.sql("SELECT details FROM travel_offers WHERE id = ?")
                .param(journey.getTravelOfferId()).query(String.class).single();
        return LocalDateTime.parse(json.readTree(details).path("arrival").asString());
    }

    private List<Entry> entries(Long tripId, List<Booking> bookings) {
        List<Entry> entries = new ArrayList<>();
        for (Booking booking : bookings) {
            // Times come from the original offer, because delays are counted from the timetable.
            LocalDateTime planned = jdbc.sql("SELECT starts_at FROM travel_offers WHERE id = ?")
                    .param(booking.getTravelOfferId()).query(LocalDateTime.class).single();
            entries.add(new Entry(booking.getId(), null, booking.getType(), booking.getTitle(), planned));
        }
        jdbc.sql("SELECT i.id, i.title, d.itinerary_date AS day, i.start_time " + LATEST_ITEMS
                + " AND i.travel_offer_id IS NULL AND i.start_time IS NOT NULL").param(tripId)
                .query(PlanItem.class).list()
                .forEach(item -> entries.add(new Entry(null, item.id(), null, item.title(),
                        item.day().atTime(item.startTime()))));
        return entries;
    }

    public List<Disruption> list(String email, Long tripId) {
        access.requireMember(email, tripId);
        return jdbc.sql("""
                SELECT id, trip_id, status, summary, changes FROM trip_disruptions
                WHERE trip_id = ? AND status <> 'REPLACED' ORDER BY id DESC LIMIT 20
                """).param(tripId).query(Row.class).list().stream()
                .map(row -> new Disruption(row.id(), row.status(), row.summary(), changes(row))).toList();
    }

    /** If a provider fails, everything stays as it was in our records and the user can try again. */
    @Transactional
    public void approve(String email, Long tripId, Long disruptionId) {
        access.requireEditor(email, tripId);
        Row disruption = lockProposal(tripId, disruptionId);
        for (Change change : changes(disruption)) {
            if (change.action() == Action.MOVE) {
                booked.move(change.bookingId(), change.to());
                moveItem(tripId, change);
            } else if (change.action() == Action.LATER) {
                moveItem(tripId, change);
            } else if (change.action() == Action.CANCEL) {
                booked.cancel(change.bookingId());
                note(itemOf(tripId, change.bookingId()), "Cancelled because of a delay");
            } else {
                note(Optional.of(change.itemId()), "Skipped because of a delay");
            }
        }
        setStatus(disruptionId, "RESOLVED");
        outbox.add(Outbox.TRIP_TOPIC, "DisruptionResolved", tripId, Map.of());
    }

    @Transactional
    public void dismiss(String email, Long tripId, Long disruptionId) {
        access.requireEditor(email, tripId);
        lockProposal(tripId, disruptionId);
        setStatus(disruptionId, "DISMISSED");
    }

    private Row lockProposal(Long tripId, Long disruptionId) {
        Row row = jdbc.sql("""
                SELECT id, trip_id, status, summary, changes FROM trip_disruptions
                WHERE id = ? AND trip_id = ? FOR UPDATE
                """).params(disruptionId, tripId).query(Row.class).optional()
                .orElseThrow(() -> new TripNotFoundException("Proposal not found"));
        if (!row.status().equals("PROPOSED")) {
            throw new ConflictException("This proposal is no longer open.");
        }
        return row;
    }

    private void moveItem(Long tripId, Change change) {
        Optional<Long> item = itemOf(tripId, change.bookingId());
        if (item.isEmpty()) {
            return;
        }
        // The new time may be on the next day.
        jdbc.sql("""
                UPDATE itinerary_items i JOIN itinerary_days old ON old.id = i.day_id
                LEFT JOIN itinerary_days new
                    ON new.itinerary_id = old.itinerary_id AND new.itinerary_date = ?
                SET i.day_id = COALESCE(new.id, i.day_id), i.start_time = ?, i.end_time = NULL
                WHERE i.id = ?
                """).params(change.to().toLocalDate(), change.to().toLocalTime(), item.get()).update();
        note(item, "Moved because of a delay");
    }

    private Optional<Long> itemOf(Long tripId, Long bookingId) {
        return jdbc.sql("SELECT i.id " + LATEST_ITEMS
                + " AND i.travel_offer_id = (SELECT b.travel_offer_id FROM bookings b WHERE b.id = ?)")
                .params(tripId, bookingId).query(Long.class).optional();
    }

    private void note(Optional<Long> item, String text) {
        item.ifPresent(id -> jdbc.sql("""
                UPDATE itinerary_items SET description = CONCAT(?, '. ', COALESCE(description, '')) WHERE id = ?
                """).params(text, id).update());
    }

    private void setStatus(Long disruptionId, String status) {
        jdbc.sql("UPDATE trip_disruptions SET status = ? WHERE id = ?").params(status, disruptionId).update();
    }

    private List<Change> changes(Row row) {
        return json.readValue(row.changes(), new TypeReference<>() { });
    }
}
