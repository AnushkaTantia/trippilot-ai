package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.destination.config.GeoapifyProperties;
import com.trippilot.places.HotelInfo;
import com.trippilot.places.Place;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.PlaceProvider;
import com.trippilot.places.Point;
import com.trippilot.places.RouteService;
import com.trippilot.places.Seasons;
import com.trippilot.places.VisitInfo;
import com.trippilot.places.WeatherService;
import com.trippilot.places.WeatherService.Climate;
import com.trippilot.travel.Offer;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.Party;

import tools.jackson.databind.json.JsonMapper;

/** In-memory travel world: home is Bhubaneswar, the destination is Kochi, about 1,500 km away. */
public class FakeTravel implements PlaceProvider {

    public static final Clock CLOCK = Clock.fixed(
            Instant.parse("2027-01-01T04:00:00Z"), ZoneId.of("Asia/Kolkata"));
    static final Point HOME = new Point(20.29, 85.82);
    /** Near enough to go there by cab. */
    static final Point RAYAGADA = new Point(19.17, 83.42);
    /** Too far for a cab. */
    static final Point KORAPUT = new Point(18.81, 82.71);
    static final Point KOCHI = new Point(9.96, 76.24);

    int flightPrice = 6000;
    int flightHour = 10;
    /** A second flight at five in the morning, if there is one. */
    int earlyFlightPrice;
    int trainHours = 30;
    int busHours = 4;
    /** Where the bus stand is the only thing nearby: planes and trains end far away. */
    boolean isFarFromTheRailway;
    Point famousSight;
    VisitInfo famousVisit;
    VisitInfo sightsVisit;
    Climate climate;
    List<Place> restaurants;

    public PlanAssembler assembler() {
        ProviderCalls calls = new ProviderCalls();
        RouteService routes = new RouteService(null, new GeoapifyProperties("", ""), calls, null);
        WeatherService weather = new WeatherService(null, null, calls, null, CLOCK) {
            @Override
            public Map<LocalDate, DailyWeather> forecast(Point point, LocalDate from, LocalDate to) {
                return Map.of();
            }

            @Override
            public Optional<Climate> climate(Point point, LocalDate from, LocalDate to) {
                return Optional.ofNullable(climate);
            }
        };
        Seasons seasons = new Seasons(new JsonMapper());
        JourneyPlanner journeys = new JourneyPlanner(this::flights, this::trains, this::buses, this::cabs, routes,
                seasons);
        return new PlanAssembler(this, routes, weather, journeys, this::hotels, this::cabs,
                new SightseeingPlanner(this::cabs, this::tables), seasons, CLOCK);
    }

    @Override
    public List<Place> findLocations(String text) {
        return switch (text) {
            case "Bhubaneswar" -> List.of(place("home", text, HOME));
            case "Kochi", "Cochin" -> List.of(place("kochi", "Kochi", KOCHI));
            case "Rayagada" -> List.of(place("rayagada", text, RAYAGADA));
            case "Koraput" -> List.of(place("koraput", text, KORAPUT));
            case "Leh" -> List.of(place("leh", text, new Point(34.153, 77.577)));
            case "Kedarnath" -> List.of(place("kedarnath", text, new Point(30.735, 79.067)));
            default -> List.of();
        };
    }

    @Override
    public List<Place> findNearby(Point center, PlaceKind kind, int limit) {
        if (restaurants != null && kind == PlaceKind.RESTAURANT) {
            return restaurants;
        }
        List<Place> places = new ArrayList<>();
        if (famousSight != null && kind == PlaceKind.SIGHTS) {
            places.add(new Place("famous", "Famous Palace", "India", famousSight.latitude(),
                    famousSight.longitude(), "test", famousVisit));
        }
        for (int i = 1; i <= 12; i++) {
            places.add(new Place(kind + "-" + i, kind + " " + i, kind + " " + i + ", India",
                    center.latitude() + i * 0.004, center.longitude() + (i % 3) * 0.004, "test",
                    kind == PlaceKind.SIGHTS ? sightsVisit : null, null, kind != PlaceKind.HOTEL ? null
                            : new HotelInfo("12 MG Road", null, null, "14:00", null, "+91 484 266 8221", null, null)));
        }
        return places;
    }

    private static Place place(String id, String name, Point point) {
        return new Place(id, name, name + ", India", point.latitude(), point.longitude(), "test");
    }

    List<Offer> flights(Point from, Point to, LocalDate date, Party party) {
        if (isFarFromTheRailway) {
            return List.of();
        }
        List<Offer> offers = new ArrayList<>();
        offers.add(journey(OfferType.FLIGHT, "Economy", date.atTime(flightHour, 0), 3, flightPrice, from, to, party));
        if (earlyFlightPrice > 0) {
            offers.add(journey(OfferType.FLIGHT, "Economy", date.atTime(5, 0), 3, earlyFlightPrice, from, to, party));
        }
        return offers;
    }

    List<Offer> trains(Point from, Point to, LocalDate date, Party party) {
        if (isFarFromTheRailway) {
            return List.of();
        }
        return List.of(
                journey(OfferType.TRAIN, "Sleeper (SL)", date.atTime(13, 0), trainHours, 900, from, to, party),
                journey(OfferType.TRAIN, "AC 3 Tier (3A)", date.atTime(13, 0), trainHours, 2300, from, to, party));
    }

    /** Not to Kochi, which is too far away. */
    List<Offer> buses(Point from, Point to, LocalDate date, Party party) {
        if (from.distanceTo(to) > 700) {
            return List.of();
        }
        return List.of(
                journey(OfferType.BUS, "Ordinary seat", date.atTime(9, 0), busHours, 400, from, to, party),
                journey(OfferType.BUS, "AC seat", date.atTime(9, 0), busHours, 700, from, to, party));
    }

    private static Offer journey(OfferType type, String travelClass, LocalDateTime departure, int hours,
            int price, Point from, Point to, Party party) {
        String arrival = departure.plusHours(hours).toString();
        int total = price * party.travelers();
        Map<String, Object> details = new HashMap<>(Map.of(
                "travelClass", travelClass, "fromCity", "A", "toCity", "B",
                "fromLatitude", from.latitude() + 0.05, "fromLongitude", from.longitude(),
                "toLatitude", to.latitude() + 0.05, "toLongitude", to.longitude(),
                "departure", departure.toString(), "arrival", arrival));
        details.put("priceLow", total * 0.8);
        details.put("priceHigh", total * 1.5);
        if (type == OfferType.TRAIN) {
            details.put("trains", List.of(Map.of("number", "12345", "name", "Test Express", "from", "A", "to", "B",
                    "departure", departure.toString(), "arrival", arrival)));
        }
        return offer(type, type + " " + travelClass, total, details);
    }

    List<Offer> hotels(List<Place> hotels, LocalDate checkIn, LocalDate checkOut, Party party) {
        long nights = checkOut.toEpochDay() - checkIn.toEpochDay();
        List<Offer> offers = new ArrayList<>();
        String[] comforts = {"BUDGET", "STANDARD", "PREMIUM"};
        for (int i = 0; i < 3; i++) {
            offers.add(offer(OfferType.HOTEL, hotels.get(i).name(), (int) nights * 1500 * (i + 1) * party.rooms(), Map.of(
                    "placeId", hotels.get(i).id(), "comfort", comforts[i], "nights", nights, "rooms", party.rooms())));
        }
        return offers;
    }

    List<Offer> cabs(double km, int passengers, LocalDateTime pickup) {
        return List.of(offer(OfferType.CAB, "Hatchback cab", (int) (80 + km * 12), Map.of()),
                offer(OfferType.CAB, "Sedan cab", (int) (120 + km * 15), Map.of()),
                offer(OfferType.CAB, "SUV cab", (int) (180 + km * 21), Map.of()));
    }

    List<Offer> tables(List<Place> restaurants, LocalDateTime time, int partySize) {
        return restaurants.stream().map(restaurant -> offer(OfferType.RESTAURANT,
                "Table at " + restaurant.name(), 0, Map.of("averageCostPerPerson", 400))).toList();
    }

    private static Offer offer(OfferType type, String title, int price, Map<String, Object> details) {
        return new Offer(java.util.UUID.randomUUID().toString(), type, "Test", title,
                BigDecimal.valueOf(price).setScale(2), "INR", CLOCK.instant().plusSeconds(3600), details);
    }
}
