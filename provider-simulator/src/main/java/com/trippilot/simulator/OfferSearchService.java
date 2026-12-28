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
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

import org.springframework.stereotype.Service;

/**
 * Generates believable offers. The same search always gives the same prices, because the
 * random generator is seeded from the search itself.
 */
@Service
class OfferSearchService {

    record Place(String id, String name) { }

    private record TrainClass(String code, String label, double ratePerKm, double minimumFare) { }

    private record BusClass(String label, double ratePerKm, double minimumFare) { }

    private record CabClass(String label, int seats, double baseFare, double ratePerKm) { }

    private static final Duration OFFER_VALIDITY = Duration.ofMinutes(60);
    private static final String CURRENCY = "INR";
    private static final double RAIL_DETOUR_FACTOR = 1.25;
    /** Below this age, children fly on the lap of an adult for a fixed fee. */
    private static final int LAP_AGE = 2;
    private static final BigDecimal LAP_FEE = new BigDecimal("3000.00");
    /** Below this age, children go by train for free, without a berth. */
    private static final int FREE_TRAIN_AGE = 5;

    private static final List<String> AIRLINES = List.of("SimAir", "BlueKite", "Marigold Airways", "Monsoon Jet");
    private static final int[] FLIGHT_HOURS = {6, 10, 15, 19};
    private static final int[] TRAIN_HOURS = {6, 13, 17, 21};
    private static final List<TrainClass> TRAIN_CLASSES = List.of(
            new TrainClass("SL", "Sleeper", 0.60, 150),
            new TrainClass("3A", "AC 3 Tier", 1.55, 500),
            new TrainClass("2A", "AC 2 Tier", 2.20, 750));
    private static final double ROAD_DETOUR_FACTOR = 1.3;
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
    private final Clock clock;

    OfferSearchService(OfferRepository offers, Clock clock) {
        this.offers = offers;
        this.clock = clock;
    }

    List<Offer> flights(double fromLat, double fromLon, double toLat, double toLon,
            LocalDate date, int travelers, List<Integer> childAges) {

        Hub from = Hub.nearestAirport(fromLat, fromLon);
        Hub to = Hub.nearestAirport(toLat, toLon);
        double km = from.distanceTo(to);
        if (km < 200) {
            return List.of();
        }

        List<Offer> results = new ArrayList<>();
        for (int i = 0; i < FLIGHT_HOURS.length; i++) {
            Random random = seeded("flight", from.city(), to.city(), date, i);
            int minutes = (int) Math.round(km / 700 * 60 + 40);
            LocalDateTime departure = date.atTime(FLIGHT_HOURS[i], random.nextInt(12) * 5);
            BigDecimal perPerson = money((2200 + km * 3.2) * (0.85 + random.nextDouble() * 0.5));
            Map<String, Object> details = journey(from, to, departure, minutes, km, travelers, perPerson);
            details.put("number", "SM-" + (100 + random.nextInt(900)));
            details.put("travelClass", "Economy");
            results.add(build(OfferType.FLIGHT, AIRLINES.get(i),
                    from.city() + " → " + to.city() + " flight", flightPrice(perPerson, travelers, childAges), details));
        }
        return offers.saveAll(results);
    }

    List<Offer> trains(double fromLat, double fromLon, double toLat, double toLon,
            LocalDate date, int travelers, List<Integer> childAges) {

        Hub from = Hub.nearestStation(fromLat, fromLon);
        Hub to = Hub.nearestStation(toLat, toLon);
        double km = from.distanceTo(to) * RAIL_DETOUR_FACTOR;
        if (km < 30) {
            return List.of();
        }

        List<Offer> results = new ArrayList<>();
        for (int i = 0; i < TRAIN_HOURS.length; i++) {
            Random random = seeded("train", from.city(), to.city(), date, i);
            int minutes = (int) Math.round(km / (52 + random.nextInt(22)) * 60);
            LocalDateTime departure = date.atTime(TRAIN_HOURS[i], random.nextInt(12) * 5);
            String number = "S" + (10000 + random.nextInt(9999));
            for (TrainClass trainClass : TRAIN_CLASSES) {
                BigDecimal perPerson = money(
                        Math.max(trainClass.minimumFare(), km * trainClass.ratePerKm()));
                Map<String, Object> details =
                        journey(from, to, departure, minutes, km, travelers, perPerson);
                details.put("number", number);
                details.put("travelClass", trainClass.label() + " (" + trainClass.code() + ")");
                results.add(build(OfferType.TRAIN, "SimRail",
                        from.city() + " → " + to.city() + " train",
                        perPerson.multiply(BigDecimal.valueOf(travelers - younger(childAges, FREE_TRAIN_AGE))), details));
            }
        }
        return offers.saveAll(results);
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
        int[] hours = km / 44 * 60 + climb < LONG_RIDE_MINUTES ? SHORT_BUS_HOURS : LONG_BUS_HOURS;
        List<Offer> results = new ArrayList<>();
        for (int i = 0; i < hours.length; i++) {
            Random random = seeded("bus", from.city(), to.city(), date, i);
            int minutes = (int) Math.round(km / (40 + random.nextInt(9)) * 60) + climb;
            LocalDateTime departure = date.atTime(hours[i], random.nextInt(12) * 5);
            for (BusClass busClass : List.of(ORDINARY, hours[i] < NIGHT_STARTS ? AC_SEAT : AC_SLEEPER)) {
                BigDecimal perPerson = money(Math.max(busClass.minimumFare(), km * busClass.ratePerKm()));
                Map<String, Object> details = journey(from, to, departure, minutes, km, travelers, perPerson);
                details.put("travelClass", busClass.label());
                results.add(build(OfferType.BUS, "SimBus", from.city() + " → " + to.city() + " bus",
                        perPerson.multiply(BigDecimal.valueOf(travelers)), details));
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
            Random random = seeded("hotel", hotel.id());
            BigDecimal perNight = money(1100 + Math.pow(random.nextDouble(), 2) * 7500);
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("placeId", hotel.id());
            details.put("hotelName", hotel.name());
            details.put("checkIn", checkIn.toString());
            details.put("checkOut", checkOut.toString());
            details.put("nights", nights);
            details.put("rooms", rooms);
            details.put("pricePerRoomPerNight", perNight);
            details.put("comfort", perNight.intValue() < 2200 ? "BUDGET"
                    : perNight.intValue() < 4500 ? "STANDARD" : "PREMIUM");
            return build(OfferType.HOTEL, "SimStay", hotel.name(),
                    perNight.multiply(BigDecimal.valueOf(nights * rooms)), details);
        }).toList());
    }

    List<Offer> cabs(double distanceKm, int passengers, LocalDateTime pickup) {
        return offers.saveAll(CABS.stream().map(cab -> {
            int vehicles = (passengers + cab.seats() - 1) / cab.seats();
            BigDecimal perVehicle = money(cab.baseFare() + distanceKm * cab.ratePerKm());
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("vehicleType", cab.label());
            details.put("vehicles", vehicles);
            details.put("seats", cab.seats());
            details.put("distanceKm", Math.round(distanceKm * 10) / 10.0);
            details.put("pickup", pickup.toString());
            return build(OfferType.CAB, "SimCabs", cab.label() + " cab",
                    perVehicle.multiply(BigDecimal.valueOf(vehicles)), details);
        }).toList());
    }

    List<Offer> tables(List<Place> restaurants, LocalDateTime time, int partySize) {
        return offers.saveAll(restaurants.stream().map(restaurant -> {
            Random random = seeded("restaurant", restaurant.id());
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("placeId", restaurant.id());
            details.put("time", time.toString());
            details.put("partySize", partySize);
            details.put("averageCostPerPerson", money(200 + random.nextDouble() * 600));
            // Reserving is free; the food is paid for at the restaurant.
            return build(OfferType.RESTAURANT, "SimTable", "Table at " + restaurant.name(),
                    BigDecimal.ZERO, details);
        }).toList());
    }

    private Map<String, Object> journey(Hub from, Hub to, LocalDateTime departure, int minutes,
            double km, int travelers, BigDecimal perPerson) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("fromCity", from.city());
        details.put("fromLatitude", from.latitude());
        details.put("fromLongitude", from.longitude());
        details.put("toCity", to.city());
        details.put("toLatitude", to.latitude());
        details.put("toLongitude", to.longitude());
        details.put("departure", departure.toString());
        details.put("arrival", departure.plusMinutes(minutes).toString());
        details.put("durationMinutes", minutes);
        details.put("distanceKm", Math.round(km));
        details.put("travelers", travelers);
        details.put("pricePerPerson", perPerson);
        return details;
    }

    /** Each adult can take one baby on the lap. Another one needs a seat. */
    private static BigDecimal flightPrice(BigDecimal perPerson, int travelers, List<Integer> childAges) {
        int onLap = Math.min(younger(childAges, LAP_AGE), travelers - childAges.size());
        return perPerson.multiply(BigDecimal.valueOf(travelers - onLap)).add(LAP_FEE.multiply(BigDecimal.valueOf(onLap)));
    }

    private static int younger(List<Integer> childAges, int age) {
        return (int) childAges.stream().filter(child -> child < age).count();
    }

    private Offer build(OfferType type, String provider, String title, BigDecimal price,
            Map<String, Object> details) {
        Instant expiresAt = clock.instant().plus(OFFER_VALIDITY).truncatedTo(ChronoUnit.SECONDS);
        return new Offer(UUID.randomUUID().toString(), type, provider, title, price,
                CURRENCY, expiresAt, details);
    }

    private static Random seeded(Object... parts) {
        return new Random(Objects.hash(parts) * 31L);
    }

    private static BigDecimal money(double value) {
        return BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP).setScale(2);
    }
}
