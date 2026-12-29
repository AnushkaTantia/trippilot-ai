package com.trippilot.simulator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.trippilot.simulator.Prices.Level;
import com.trippilot.simulator.Prices.Range;
import com.trippilot.simulator.Timetable.Ride;
import com.trippilot.simulator.Timetable.Station;
import com.trippilot.simulator.Timetable.Way;

/**
 * What the travel companies probably offer. Trains come from a real timetable. For flights and buses only the usual
 * times of day are known, and prices are always estimates, see {@link Prices}.
 */
@Service
class OfferSearchService {

    /** @param stars of a hotel, if known */
    record Place(String id, String name, Double stars) { }

    private record BusClass(String label, double ratePerKm, double minimumFare) { }

    private record CabClass(String label, int seats, double baseFare, double ratePerKm) { }

    private static final Duration OFFER_VALIDITY = Duration.ofMinutes(60);
    private static final String CURRENCY = "INR";
    /** Below this age, children fly on the lap of an adult for a fixed fee. */
    private static final int LAP_AGE = 2;
    private static final Range LAP_FEE = new Range(3000, 2500, 3500);
    /** Below this age, children go by train for free, without a berth. */
    private static final int FREE_TRAIN_AGE = 5;

    private static final int[] FLIGHT_HOURS = {6, 10, 15, 19};
    private static final double SHORTEST_FLIGHT_KM = 200;
    /** Nearly every other airport has flights to one of these. Between small ones, people have to change. */
    private static final Set<String> BIG_AIRPORTS = Set.of("Delhi", "Mumbai", "Bengaluru", "Hyderabad", "Chennai",
            "Kolkata");
    private static final int CHANGE_MINUTES = 150;
    private static final double ROAD_DETOUR_FACTOR = 1.3;
    private static final double BUS_KMH = 44;
    private static final double SHORTEST_BUS_KM = 30;
    private static final double LONGEST_BUS_KM = 900;
    /** Further away than this, for example on an island, a bus stand is of no use. */
    private static final double BUS_STAND_KM = 75;
    /** The last part of the road, up into the hills. */
    private static final int HILL_MINUTES = 90;
    private static final int LONG_RIDE_MINUTES = 5 * 60;
    private static final int NIGHT_STARTS = 19;
    private static final int[] SHORT_BUS_HOURS = {6, 9, 13, 17};
    private static final int[] LONG_BUS_HOURS = {6, 9, 19, 21};
    private static final BusClass ORDINARY = new BusClass("Ordinary seat", 1.45, 40);
    private static final BusClass AC_SEAT = new BusClass("AC seat", 2.10, 120);
    private static final BusClass AC_SLEEPER = new BusClass("AC sleeper", 2.80, 400);
    private static final List<CabClass> CABS = List.of(
            new CabClass("Hatchback", 4, 80, 12),
            new CabClass("Sedan", 4, 120, 15),
            new CabClass("SUV", 6, 180, 21));

    private final OfferRepository offers;
    private final Timetable timetable;
    private final Clock clock;

    OfferSearchService(OfferRepository offers, Timetable timetable, Clock clock) {
        this.offers = offers;
        this.timetable = timetable;
        this.clock = clock;
    }

    List<Offer> flights(double fromLat, double fromLon, double toLat, double toLon,
            LocalDate date, int travelers, List<Integer> childAges) {

        Hub from = Hub.nearestAirport(fromLat, fromLon);
        Hub to = Hub.nearestAirport(toLat, toLon);
        double km = from.distanceTo(to);
        if (km < SHORTEST_FLIGHT_KM) {
            return List.of();
        }

        boolean isDirect = BIG_AIRPORTS.contains(from.city()) || BIG_AIRPORTS.contains(to.city());
        int minutes = rounded(km / 700 * 60 + 40) + (isDirect ? 0 : CHANGE_MINUTES);
        Range price = flightPrice(Prices.flight(km, isDirect), travelers, childAges);
        List<Offer> results = new ArrayList<>();
        for (int hour : FLIGHT_HOURS) {
            Map<String, Object> details = journey(place(from), place(to), date.atTime(hour, 0), minutes, km,
                    travelers);
            details.put("travelClass", "Economy");
            details.put("changes", isDirect ? 0 : 1);
            results.add(build(OfferType.FLIGHT, "Airline", from.city() + " → " + to.city() + " flight", price,
                    details));
        }
        return offers.saveAll(results);
    }

    List<Offer> trains(double fromLat, double fromLon, double toLat, double toLon,
            LocalDate date, int travelers, List<Integer> childAges) {

        List<Offer> results = new ArrayList<>();
        for (Way way : timetable.search(fromLat, fromLon, toLat, toLon)) {
            for (String travelClass : way.classes()) {
                results.add(train(way, travelClass, date, travelers, childAges));
            }
        }
        return offers.saveAll(results);
    }

    private Offer train(Way way, String code, LocalDate date, int travelers, List<Integer> childAges) {
        Ride first = way.rides().getFirst();
        Ride last = way.rides().getLast();
        Station from = timetable.start(first);
        Station to = timetable.end(last);
        LocalDateTime departure = date.atStartOfDay().plusMinutes(first.leaves());
        Map<String, Object> details = journey(from, to, departure, way.minutes(),
                way.rides().stream().mapToInt(Ride::kilometres).sum(), travelers);
        // The open data has no word for the first class of a train with seats only.
        String travelClass = code.equals("1A") && way.classes().equals(List.of("1A", "CC")) ? "EC" : code;
        details.put("travelClass", Prices.TRAIN_CLASSES.get(travelClass));
        details.put("changes", way.rides().size() - 1);
        details.put("trains", rides(way, departure));
        details.put("daily", way.isDaily());
        Range perPerson = way.rides().stream()
                .map(ride -> Prices.train(ride.train().type(), travelClass, ride.kilometres()))
                .reduce(Range::plus).orElseThrow();
        return build(OfferType.TRAIN, "Indian Railways", from.name() + " → " + to.name() + " train",
                perPerson.times(travelers - younger(childAges, FREE_TRAIN_AGE)), details);
    }

    private List<Map<String, String>> rides(Way way, LocalDateTime departure) {
        List<Map<String, String>> rides = new ArrayList<>();
        LocalDateTime time = departure;
        for (Ride ride : way.rides()) {
            LocalDateTime leaves = rides.isEmpty() ? time : time.plusMinutes(way.waitMinutes());
            time = leaves.plusMinutes(ride.minutes());
            rides.add(Map.of("number", ride.train().number(), "name", ride.train().name(),
                    "from", timetable.start(ride).name(), "to", timetable.end(ride).name(),
                    "departure", leaves.toString(), "arrival", time.toString()));
        }
        return rides;
    }

    /** Children count like adults, because every bus company has its own rule for them. */
    List<Offer> buses(double fromLat, double fromLon, double toLat, double toLon, LocalDate date, int travelers) {
        Hub from = Hub.nearestBusStand(fromLat, fromLon);
        Hub to = Hub.nearestBusStand(toLat, toLon);
        double km = from.distanceTo(to) * ROAD_DETOUR_FACTOR;
        if (km < SHORTEST_BUS_KM || km > LONGEST_BUS_KM
                || Hub.distanceKm(fromLat, fromLon, from.latitude(), from.longitude()) > BUS_STAND_KM
                || Hub.distanceKm(toLat, toLon, to.latitude(), to.longitude()) > BUS_STAND_KM) {
            return List.of();
        }

        int climb = from.hills() || to.hills() ? HILL_MINUTES : 0;
        int[] hours = km / BUS_KMH * 60 + climb < LONG_RIDE_MINUTES ? SHORT_BUS_HOURS : LONG_BUS_HOURS;
        List<Offer> results = new ArrayList<>();
        int minutes = rounded(km / BUS_KMH * 60) + climb;
        for (int hour : hours) {
            for (BusClass busClass : List.of(ORDINARY, hour < NIGHT_STARTS ? AC_SEAT : AC_SLEEPER)) {
                Map<String, Object> details = journey(place(from), place(to), date.atTime(hour, 0), minutes, km,
                        travelers);
                details.put("travelClass", busClass.label());
                results.add(build(OfferType.BUS, "Bus company", from.city() + " → " + to.city() + " bus",
                        Prices.bus(km, busClass.ratePerKm(), busClass.minimumFare()).times(travelers), details));
            }
        }
        return offers.saveAll(results);
    }

    List<Offer> hotels(List<Place> hotels, LocalDate checkIn, LocalDate checkOut, int rooms) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }

        return offers.saveAll(hotels.stream().map(hotel -> {
            Optional<Level> level = Prices.levelOf(hotel.name(), hotel.stars());
            Range perNight = Prices.room(level.orElse(Level.STANDARD));
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("placeId", hotel.id());
            details.put("hotelName", hotel.name());
            details.put("checkIn", checkIn.toString());
            details.put("checkOut", checkOut.toString());
            details.put("nights", nights);
            details.put("rooms", rooms);
            details.put("comfort", level.orElse(Level.STANDARD).name());
            details.put("pricePerRoomPerNight", money(perNight.usual()));
            details.put("levelKnown", level.isPresent());
            return build(OfferType.HOTEL, "Hotel", hotel.name(), perNight.times(nights * rooms), details);
        }).toList());
    }

    List<Offer> cabs(double distanceKm, int passengers, LocalDateTime pickup) {
        return offers.saveAll(CABS.stream().map(cab -> {
            int vehicles = (passengers + cab.seats() - 1) / cab.seats();
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("vehicleType", cab.label());
            details.put("vehicles", vehicles);
            details.put("seats", cab.seats());
            details.put("distanceKm", Math.round(distanceKm * 10) / 10.0);
            details.put("pickup", pickup.toString());
            return build(OfferType.CAB, "Cab company", cab.label() + " cab",
                    Prices.cab(cab.baseFare(), cab.ratePerKm(), distanceKm).times(vehicles), details);
        }).toList());
    }

    List<Offer> tables(List<Place> restaurants, LocalDateTime time, int partySize) {
        return offers.saveAll(restaurants.stream().map(restaurant -> {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("placeId", restaurant.id());
            details.put("time", time.toString());
            details.put("partySize", partySize);
            details.put("averageCostPerPerson", Prices.MEAL);
            // Reserving is free; the food is paid for at the restaurant.
            return build(OfferType.RESTAURANT, "Restaurant", "Table at " + restaurant.name(), new Range(0, 0, 0),
                    details);
        }).toList());
    }

    private static Station place(Hub hub) {
        return new Station(hub.city(), hub.latitude(), hub.longitude());
    }

    private static Map<String, Object> journey(Station from, Station to, LocalDateTime departure, int minutes,
            double km, int travelers) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("fromCity", from.name());
        details.put("fromLatitude", from.latitude());
        details.put("fromLongitude", from.longitude());
        details.put("toCity", to.name());
        details.put("toLatitude", to.latitude());
        details.put("toLongitude", to.longitude());
        details.put("departure", departure.toString());
        details.put("arrival", departure.plusMinutes(minutes).toString());
        details.put("durationMinutes", minutes);
        details.put("distanceKm", Math.round(km));
        details.put("travelers", travelers);
        return details;
    }

    /** Each adult can take one baby on the lap. Another one needs a seat. */
    private static Range flightPrice(Range perPerson, int travelers, List<Integer> childAges) {
        int onLap = Math.min(younger(childAges, LAP_AGE), travelers - childAges.size());
        return perPerson.times(travelers - onLap).plus(LAP_FEE.times(onLap));
    }

    private static int younger(List<Integer> childAges, int age) {
        return (int) childAges.stream().filter(child -> child < age).count();
    }

    private Offer build(OfferType type, String provider, String title, Range price, Map<String, Object> details) {
        details.put("priceLow", money(price.low()));
        details.put("priceHigh", money(price.high()));
        details.put("pricesAsOf", Prices.AS_OF);
        Instant expiresAt = clock.instant().plus(OFFER_VALIDITY).truncatedTo(ChronoUnit.SECONDS);
        return new Offer(UUID.randomUUID().toString(), type, provider, title, money(price.usual()),
                CURRENCY, expiresAt, details);
    }

    /** To five minutes, because nobody knows it better. */
    private static int rounded(double minutes) {
        return (int) Math.round(minutes / 5) * 5;
    }

    private static BigDecimal money(double value) {
        return BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).setScale(2);
    }
}
