package com.trippilot.traveller;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.trip.service.TripAccess;
import com.trippilot.traveller.Traveller.Berth;
import com.trippilot.traveller.Traveller.Gender;
import com.trippilot.traveller.Traveller.Meal;
import com.trippilot.traveller.Traveller.Seat;
import com.trippilot.user.service.CurrentUser;

/** The people somebody travels with, and who of them comes on which trip. */
@Service
public class TravellerService {

    /**
     * @param birthDate only for people who can book for the others, null for everybody else
     * @param age       on the first day of the trip, because tickets count that day
     * @param savedBy   the member of the trip who added them
     */
    public record TripTraveller(Long id, String name, LocalDate birthDate, int age, Gender gender, Berth berth,
            Seat seat, Meal meal, String savedBy, boolean mine) { }

    /** @param places how many people the trip is planned for */
    public record TripTravellers(int places, List<TripTraveller> travellers) { }

    private record Row(Long id, String name, LocalDate birthDate, Gender gender, Berth berth, Seat seat, Meal meal,
            Long userId, String savedBy) { }

    static final int MOST = 30;
    private static final int OLDEST = 120;
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    /** Digits are not part of a name. This also keeps ID numbers out. */
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{M}][\\p{L}\\p{M}.'’ -]*");

    private final CurrentUser currentUser;
    private final TripAccess access;
    private final TripRepository trips;
    private final JdbcClient jdbc;
    private final Clock clock;

    TravellerService(CurrentUser currentUser, TripAccess access, TripRepository trips, JdbcClient jdbc, Clock clock) {
        this.currentUser = currentUser;
        this.access = access;
        this.trips = trips;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public List<Traveller> list(String email) {
        return jdbc.sql("""
                SELECT id, name, birth_date, gender, berth, seat, meal FROM travellers WHERE user_id = ? ORDER BY id""")
                .param(currentUser.require(email).getId()).query(Traveller.class).list();
    }

    /** @return the id */
    @Transactional
    public Long add(String email, Traveller traveller) {
        Long userId = currentUser.require(email).getId();
        if (list(email).size() >= MOST) {
            throw new ConflictException("You can save %d people. Delete somebody first.".formatted(MOST));
        }
        KeyHolder key = new GeneratedKeyHolder();
        write("""
                INSERT INTO travellers (user_id, name, birth_date, gender, berth, seat, meal, created_at)
                VALUES (:user, :name, :birthDate, :gender, :berth, :seat, :meal, :now)""", traveller)
                .param("user", userId).param("now", LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
                .update(key);
        return key.getKey().longValue();
    }

    @Transactional
    public void change(String email, Long id, Traveller traveller) {
        requireMine(email, id);
        write("""
                UPDATE travellers SET name = :name, birth_date = :birthDate, gender = :gender, berth = :berth,
                    seat = :seat, meal = :meal WHERE id = :id""", traveller).param("id", id).update();
    }

    /** Also takes them out of all trips. */
    @Transactional
    public void delete(String email, Long id) {
        requireMine(email, id);
        jdbc.sql("DELETE FROM travellers WHERE id = ?").param(id).update();
    }

    private JdbcClient.StatementSpec write(String sql, Traveller traveller) {
        String name = traveller.name().strip().replaceAll("\\s+", " ");
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Please write only the name, without numbers.");
        }
        LocalDate today = LocalDate.now(clock.withZone(INDIA));
        if (traveller.birthDate().isAfter(today) || traveller.birthDate().isBefore(today.minusYears(OLDEST))) {
            throw new IllegalArgumentException("Please check the date of birth.");
        }
        return jdbc.sql(sql).param("name", name).param("birthDate", traveller.birthDate())
                .param("gender", text(traveller.gender())).param("berth", text(traveller.berth()))
                .param("seat", text(traveller.seat())).param("meal", text(traveller.meal()));
    }

    private static String text(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private Long requireMine(String email, Long id) {
        Long userId = currentUser.require(email).getId();
        if (jdbc.sql("SELECT COUNT(*) FROM travellers WHERE id = ? AND user_id = ?").params(id, userId)
                .query(Integer.class).single() == 0) {
            throw new TripNotFoundException("This person is no longer saved. Load the page again.");
        }
        return userId;
    }

    @Transactional(readOnly = true)
    public TripTravellers onTrip(String email, Long tripId) {
        Long userId = access.requireMember(email, tripId);
        Trip trip = trips.findById(tripId).orElseThrow();
        boolean canBook = canBook(tripId, userId);
        return new TripTravellers(trip.getTravelerCount(), jdbc.sql("""
                SELECT t.id, t.name, t.birth_date, t.gender, t.berth, t.seat, t.meal, t.user_id,
                    COALESCE(p.first_name, 'Somebody else') AS saved_by
                FROM trip_travellers x JOIN travellers t ON t.id = x.traveller_id
                LEFT JOIN user_profiles p ON p.user_id = t.user_id
                WHERE x.trip_id = ? ORDER BY t.id""").param(tripId).query(Row.class).list().stream()
                .map(row -> {
                    boolean mine = row.userId().equals(userId);
                    return new TripTraveller(row.id(), row.name(), mine || canBook ? row.birthDate() : null,
                            (int) ChronoUnit.YEARS.between(row.birthDate(), trip.getStartDate()), row.gender(),
                            row.berth(), row.seat(), row.meal(), row.savedBy(), mine);
                }).toList());
    }

    private boolean canBook(Long tripId, Long userId) {
        return trips.findEditable(tripId, userId).isPresent();
    }

    /** Everybody on a trip can add the people they saved, also those who may only look at the plan. */
    @Transactional
    public void addToTrip(String email, Long tripId, Long travellerId) {
        access.requireMember(email, tripId);
        requireMine(email, travellerId);
        // Two people adding somebody at the same moment must not exceed the number of places.
        Trip trip = trips.lock(tripId).orElseThrow();
        List<Long> already = jdbc.sql("SELECT traveller_id FROM trip_travellers WHERE trip_id = ?").param(tripId)
                .query(Long.class).list();
        if (already.contains(travellerId)) {
            return;
        }
        if (already.size() >= trip.getTravelerCount()) {
            throw new ConflictException("This trip is planned for %s. To take more people along, change the plan first."
                    .formatted(trip.getTravelerCount() == 1 ? "one person" : trip.getTravelerCount() + " people"));
        }
        jdbc.sql("INSERT INTO trip_travellers (trip_id, traveller_id) VALUES (?, ?)").params(tripId, travellerId)
                .update();
    }

    @Transactional
    public void removeFromTrip(String email, Long tripId, Long travellerId) {
        Long userId = access.requireMember(email, tripId);
        if (!canBook(tripId, userId)) {
            requireMine(email, travellerId);
        }
        jdbc.sql("DELETE FROM trip_travellers WHERE trip_id = ? AND traveller_id = ?").params(tripId, travellerId)
                .update();
    }
}
