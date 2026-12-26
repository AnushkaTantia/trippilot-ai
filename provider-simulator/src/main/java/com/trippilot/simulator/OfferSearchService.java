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

    private record CabClass(String label, int seats, double baseFare, double ratePerKm) { }

    private static final Duration OFFER_VALIDITY = Duration.ofMinutes(60);
    private static final String CURRENCY = "INR";
    private static final double RAIL_DETOUR_FACTOR = 1.25;

    private static final List<String> AIRLINES = List.of("SimAir", "BlueKite", "Marigold Airways", "Monsoon Jet");
    private static final int[] FLIGHT_HOURS = {6, 10, 15, 19};
    private static final int[] TRAIN_HOURS = {6, 13, 17, 21};
    private static final List<TrainClass> TRAIN_CLASSES = List.of(
            new TrainClass("SL", "Sleeper", 0.60, 150),
            new TrainClass("3A", "AC 3 Tier", 1.55, 500),
            new TrainClass("2A", "AC 2 Tier", 2.20, 750));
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
            LocalDate date, int travelers) {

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
            results.add(offer(OfferType.FLIGHT, AIRLINES.get(i),
                    from.city() + " → " + to.city() + " flight", perPerson, travelers, details));
        }
        return offers.saveAll(results);
    }

    List<Offer> trains(double fromLat, double fromLon, double toLat, double toLon,
            LocalDate date, int travelers) {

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
                results.add(offer(OfferType.TRAIN, "SimRail",
                        from.city() + " → " + to.city() + " train", perPerson, travelers, details));
            }
        }
        return offers.saveAll(results);
    }

    List<Offer> hotels(List<Place> hotels, LocalDate checkIn, LocalDate checkOut, int travelers) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        if (nights < 1) {
            throw new IllegalArgumentException("Check-out must be after check-in");
        }
        int rooms = (travelers + 1) / 2;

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

    private Offer offer(OfferType type, String provider, String title, BigDecimal perPerson,
            int travelers, Map<String, Object> details) {
        return build(type, provider, title,
                perPerson.multiply(BigDecimal.valueOf(travelers)), details);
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
