package com.trippilot.booking;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.booking.CancellationRules.Quote;
import com.trippilot.booking.CancellationRules.Ticket;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.events.Outbox;
import com.trippilot.itinerary.entity.Itinerary;
import com.trippilot.itinerary.repository.ItineraryRepository;
import com.trippilot.places.HotelInfo;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.PriceRange;
import com.trippilot.travel.TrainRide;
import com.trippilot.travel.TravelOffer;
import com.trippilot.travel.TravelOfferRepository;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.trip.service.TripAccess;

import tools.jackson.databind.json.JsonMapper;

/**
 * The normal way to book: travellers book on the real websites, and TripPilot tells them what to book
 * where and keeps the booking numbers together.
 */
@Service
public class OwnBookingService {

    /** Indian Railways sells tickets from 60 days before the journey. */
    static final int TRAIN_BOOKING_DAYS = 60;
    private static final int FREE_TRAIN_AGE = 5;
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    public record Site(String name, String url) { }

    /** What to type on the website. Fields that do not apply are null. */
    public record Details(String from, String to, LocalDateTime departure, LocalDateTime arrival, String travelClass,
            String place, LocalDate checkIn, LocalDate checkOut, Integer rooms, Double distanceKm, int travelers,
            List<Integer> childAges, List<TrainRide> trains, HotelInfo hotel) {

        int adults() {
            return travelers - childAges.size();
        }
    }

    /**
     * Railway tickets are sold before there is a seat. RAC: half of a side berth, and travelling is allowed. WAITING:
     * travelling is not allowed until the ticket is confirmed.
     */
    public enum TicketStatus { CONFIRMED, RAC, WAITING }

    /** @param ticketStatus only for trains, and null if nobody said */
    public record OwnBooking(Long id, String type, String title, LocalDateTime startsAt, String reference,
            BigDecimal amount, TicketStatus ticketStatus) { }

    /**
     * Something in the plan to book. {@code opensOn} is set while it is too early to book. {@code cancellation} is what
     * cancelling costs now, as far as we can know it: only for trains, and only with a price.
     */
    public record ToBook(Long offerId, OfferType type, String title, LocalDateTime startsAt, boolean ahead,
            BigDecimal estimate, PriceRange range, Details details, LocalDate opensOn, List<Site> sites,
            OwnBooking booking, Quote cancellation) { }

    /** {@code notInPlan} are bookings made for an earlier version of the plan. */
    public record BookingList(List<ToBook> toBook, List<OwnBooking> notInPlan) { }

    private final TravelOfferRepository offers;
    private final ItineraryRepository itineraries;
    private final TripRepository trips;
    private final TripAccess access;
    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;
    private final Outbox outbox;
    private final Clock clock;

    OwnBookingService(TravelOfferRepository offers, ItineraryRepository itineraries, TripRepository trips,
            TripAccess access, JdbcClient jdbc, JsonMapper json, ApplicationEventPublisher events, Outbox outbox,
            Clock clock) {
        this.offers = offers;
        this.itineraries = itineraries;
        this.trips = trips;
        this.access = access;
        this.jdbc = jdbc;
        this.json = json;
        this.events = events;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BookingList list(String email, Long tripId) {
        access.requireMember(email, tripId);
        Trip trip = trips.findById(tripId).orElseThrow();
        List<OwnBooking> notInPlan = new ArrayList<>(jdbc.sql("""
                SELECT id, type, title, starts_at, reference, amount, ticket_status FROM own_bookings
                WHERE trip_id = ? ORDER BY starts_at, id
                """).param(tripId).query(OwnBooking.class).list());
        List<ToBook> toBook = new ArrayList<>();
        for (TravelOffer offer : planned(tripId)) {
            OwnBooking booking = notInPlan.stream().filter(made -> made.type().equals(offer.getType().name())
                    && made.title().equals(offer.getTitle()) && made.startsAt().equals(offer.getStartsAt()))
                    .findFirst().orElse(null);
            notInPlan.remove(booking);
            toBook.add(toBook(trip, offer, booking));
        }
        return new BookingList(toBook, notInPlan);
    }

    private ToBook toBook(Trip trip, TravelOffer offer, OwnBooking booking) {
        Map<?, ?> found = json.readValue(offer.getDetails(), Map.class);
        Details details = details(trip, offer, found, found.get("hotel") == null ? null
                : json.convertValue(found.get("hotel"), HotelInfo.class));
        OfferType type = offer.getType();
        boolean ahead = switch (type) {
            case FLIGHT, TRAIN, BUS, HOTEL -> true;
            case CAB -> BookingSites.isOutstation(details);
            case RESTAURANT -> false;
        };
        LocalDate opens = type == OfferType.TRAIN
                ? offer.getStartsAt().toLocalDate().minusDays(TRAIN_BOOKING_DAYS) : null;
        return new ToBook(offer.getId(), type, offer.getTitle(), offer.getStartsAt(), ahead, offer.getPrice(),
                PriceRange.of(found), details,
                opens != null && opens.isAfter(LocalDate.now(clock.withZone(INDIA))) ? opens : null,
                BookingSites.forBooking(type, details, trip.getDestination()), booking,
                booking == null ? null : cancelling(details, booking));
    }

    private Quote cancelling(Details details, OwnBooking booking) {
        LocalDateTime now = LocalDateTime.now(clock.withZone(INDIA));
        if (!booking.type().equals(OfferType.TRAIN.name()) || booking.amount() == null
                || !now.isBefore(booking.startsAt())) {
            return null;
        }
        // Small children travel free, so they have no ticket to cancel.
        int children = (int) details.childAges().stream().filter(age -> age < FREE_TRAIN_AGE).count();
        return CancellationRules.train(new Ticket(OfferType.TRAIN, details.travelClass(),
                Math.max(1, details.trains().size()), Math.max(1, details.travelers() - children), 0,
                booking.amount(), booking.startsAt(), null, booking.ticketStatus()), now);
    }

    private static Details details(Trip trip, TravelOffer offer, Map<?, ?> found, HotelInfo about) {
        String place = switch (offer.getType()) {
            case HOTEL -> offer.getTitle().replaceFirst("^Check in at ", "");
            case RESTAURANT -> offer.getTitle().replaceFirst("^Dinner at ", "");
            default -> null;
        };
        boolean hotel = offer.getType() == OfferType.HOTEL;
        LocalDate checkIn = !hotel ? null : found.get("checkIn") instanceof String date ? LocalDate.parse(date)
                : offer.getStartsAt().toLocalDate();
        LocalDate checkOut = !hotel ? null : found.get("checkOut") instanceof String date ? LocalDate.parse(date)
                : trip.getEndDate();
        return new Details(text(found, "fromCity"), text(found, "toCity"), offer.getStartsAt(),
                found.get("arrival") instanceof String time ? LocalDateTime.parse(time) : null,
                text(found, "travelClass"), place, checkIn, checkOut,
                hotel ? found.get("rooms") instanceof Number rooms ? rooms.intValue() : 1 : null,
                found.get("distanceKm") instanceof Number km ? km.doubleValue() : null, trip.getTravelerCount(),
                childAges(found, trip.getTravelerCount()), TrainRide.of(found), about);
    }

    /** The number of travellers can be changed later. Ages that no longer fit are left out. */
    private static List<Integer> childAges(Map<?, ?> details, int travelers) {
        List<Integer> ages = details.get("childAges") instanceof List<?> list
                ? list.stream().filter(Integer.class::isInstance).map(Integer.class::cast).toList() : List.of();
        return ages.size() < travelers ? ages : List.of();
    }

    private static String text(Map<?, ?> details, String key) {
        return details.get(key) instanceof String text ? text : null;
    }

    /** Ticks something off as booked, or changes what was recorded about it. */
    @Transactional
    public void save(String email, Long tripId, Long offerId, String reference, BigDecimal amount,
            TicketStatus status) {
        Long userId = access.requireEditor(email, tripId);
        TravelOffer offer = planned(tripId).stream().filter(planned -> planned.getId().equals(offerId)).findFirst()
                .orElseThrow(() -> new TripNotFoundException("This is no longer part of the plan. Reload the page."));
        String number = reference == null || reference.isBlank() ? null : reference.strip();
        // Whoever booked it first stays the one who paid.
        jdbc.sql("""
                INSERT INTO own_bookings (trip_id, type, title, starts_at, reference, amount, ticket_status, booked_by,
                    created_at)
                VALUES (:trip, :type, :title, :startsAt, :reference, :amount, :status, :user, :now)
                ON DUPLICATE KEY UPDATE reference = :reference, amount = :amount, ticket_status = :status
                """).param("trip", tripId).param("type", offer.getType().name()).param("title", offer.getTitle())
                .param("startsAt", offer.getStartsAt()).param("reference", number).param("amount", amount)
                .param("status", offer.getType() == OfferType.TRAIN && status != null ? status.name() : null)
                .param("user", userId).param("now", LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)).update();
        events.publishEvent(jdbc.sql("""
                SELECT id AS booking_id, trip_id, booked_by AS paid_by, title, amount FROM own_bookings
                WHERE trip_id = ? AND type = ? AND title = ? AND starts_at = ?
                """).params(tripId, offer.getType().name(), offer.getTitle(), offer.getStartsAt())
                .query(OwnBookingChanged.class).single());
        updateReminders(tripId);
    }

    /**
     * Records that somebody cancelled it on the website where it was booked. Then it can be booked again, and what did
     * not come back stays in the costs.
     */
    @Transactional
    public void cancel(String email, Long tripId, Long bookingId, BigDecimal refund) {
        access.requireEditor(email, tripId);
        OwnBookingChanged booking = jdbc.sql("""
                SELECT id AS booking_id, trip_id, booked_by AS paid_by, title, amount FROM own_bookings
                WHERE id = ? AND trip_id = ? FOR UPDATE
                """).params(bookingId, tripId).query(OwnBookingChanged.class).optional()
                .orElseThrow(() -> new TripNotFoundException("This booking is no longer on the list."));
        BigDecimal paid = booking.amount() == null ? BigDecimal.ZERO : booking.amount();
        if (booking.amount() != null && refund.compareTo(paid) > 0) {
            throw new IllegalArgumentException("You cannot get back more than you paid.");
        }
        events.publishEvent(new OwnBookingCancelled(bookingId, tripId, booking.paidBy(), booking.title(),
                paid.subtract(refund).max(BigDecimal.ZERO)));
        remove(email, tripId, bookingId);
    }

    /** Only forgets it here. The booking itself is cancelled on the website where it was made. */
    @Transactional
    public void remove(String email, Long tripId, Long bookingId) {
        access.requireEditor(email, tripId);
        jdbc.sql("DELETE FROM own_bookings WHERE id = ? AND trip_id = ?").params(bookingId, tripId).update();
        updateReminders(tripId);
    }

    /** Sends all booked trains, buses and flights, so that the reminders can simply be replaced. */
    private void updateReminders(Long tripId) {
        List<Map<String, String>> departures = jdbc.sql("""
                SELECT title, starts_at FROM own_bookings
                WHERE trip_id = ? AND type IN ('FLIGHT', 'TRAIN', 'BUS') ORDER BY starts_at
                """).param(tripId).query((row, number) -> Map.of("title", row.getString("title"),
                        "startsAt", row.getObject("starts_at", LocalDateTime.class).toString())).list();
        outbox.add(Outbox.BOOKING_TOPIC, "OwnTravelChanged", tripId, Map.of("departures", departures));
    }

    private List<TravelOffer> planned(Long tripId) {
        return itineraries.findTopByTripIdOrderByVersionDesc(tripId).map(Itinerary::getId)
                .map(offers::findAllInItinerary).orElse(List.of());
    }
}
