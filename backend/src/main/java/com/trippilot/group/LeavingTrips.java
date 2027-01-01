package com.trippilot.group;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.ConflictException;
import com.trippilot.events.Outbox;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.service.TripService;
import com.trippilot.user.entity.User;

/** What happens to the trips of somebody who deletes their account. */
@Service
public class LeavingTrips {

    private record OwnTrip(Long id, String title, String status) { }

    private record Heir(Long userId, String name) { }

    private final JdbcClient jdbc;
    private final TripService trips;
    private final Outbox outbox;

    LeavingTrips(JdbcClient jdbc, TripService trips, Outbox outbox) {
        this.jdbc = jdbc;
        this.trips = trips;
        this.outbox = outbox;
    }

    /** Trips with others go to one of them. Trips without others are deleted. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void leaveAll(User user) {
        List<OwnTrip> own = jdbc.sql("""
                SELECT t.id, t.title, t.status FROM trips t JOIN trip_members m ON m.trip_id = t.id
                WHERE m.user_id = ? AND m.role = 'OWNER' ORDER BY t.id""")
                .param(user.getId()).query(OwnTrip.class).list();
        for (OwnTrip trip : own) {
            if (Trip.BOOKING.equals(trip.status()) || Trip.BOOKED.equals(trip.status())) {
                throw new ConflictException("Please cancel the bookings of \"" + trip.title() + "\" first.");
            }
        }
        for (OwnTrip trip : own) {
            jdbc.sql("""
                    SELECT m.user_id, COALESCE(p.first_name, 'Somebody else') AS name FROM trip_members m
                    LEFT JOIN user_profiles p ON p.user_id = m.user_id WHERE m.trip_id = ? AND m.role <> 'OWNER'
                    ORDER BY m.role = 'EDITOR' DESC, m.id LIMIT 1""").param(trip.id()).query(Heir.class).optional()
                    .ifPresentOrElse(heir -> handOver(trip.id(), user.getId(), heir),
                            () -> trips.deleteTrip(user.getEmail(), trip.id()));
        }
        for (String table : new String[] {"trip_members", "trip_comments", "item_votes", "trip_files"}) {
            jdbc.sql("DELETE FROM " + table + " WHERE user_id = ?").param(user.getId()).update();
        }
    }

    private void handOver(Long tripId, Long from, Heir heir) {
        jdbc.sql("DELETE FROM trip_members WHERE trip_id = ? AND user_id = ?").params(tripId, from).update();
        jdbc.sql("UPDATE trip_members SET role = 'OWNER' WHERE trip_id = ? AND user_id = ?")
                .params(tripId, heir.userId()).update();
        jdbc.sql("UPDATE trips SET user_id = ? WHERE id = ?").params(heir.userId(), tripId).update();
        outbox.add(Outbox.TRIP_TOPIC, "OwnerChanged", tripId, Map.of("name", heir.name()));
    }
}
