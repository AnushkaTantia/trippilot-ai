package com.trippilot.planning.plan;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.trippilot.places.Point;
import com.trippilot.places.RouteService;
import com.trippilot.places.RouteService.Route;
import com.trippilot.places.Seasons;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.travel.CabProvider;
import com.trippilot.travel.Offer;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.TransportProvider;

/** Picks the way there and the way back, trading money against time and transfers. */
@Component
class JourneyPlanner {

    /** One main leg, plus the points where the cabs before and after it start and end. */
    record Journey(Offer offer, LocalDateTime departure, LocalDateTime arrival, Point from, Point to) {

        /** Somebody who has a ticket or a car already. Only the time at the destination matters. */
        private static Journey own(LocalDateTime time, Point destination) {
            return new Journey(null, time, time, destination, destination);
        }

        boolean isOwn() {
            return offer == null;
        }

        /** In a car from door to door. A bus is not one, it has stops and a timetable. */
        boolean byRoad() {
            return !isOwn() && offer.type() == OfferType.CAB;
        }

        /** Stays the same when prices are looked up again, unlike the id of the offer. */
        String key() {
            return isOwn() ? Choices.OWN : key(offer, departure);
        }

        static String key(Offer offer, LocalDateTime departure) {
            return "%s|%s|%s".formatted(offer.type(), departure, name(offer));
        }

        /** The class of a train, bus or flight, or the kind of car. */
        static String name(Offer offer) {
            return offer.text("travelClass") == null ? offer.title() : offer.text("travelClass");
        }

        /** How long before departure to be at the airport, station or bus stand. */
        int bufferMinutes() {
            return isOwn() ? 0 : switch (offer.type()) {
                case FLIGHT -> 120;
                case TRAIN -> 45;
                case BUS -> 30;
                default -> 0;
            };
        }
    }

    record RoundTrip(Journey outbound, Journey inbound) { }

    /** Everything that is possible, whatever somebody prefers. */
    record Journeys(List<Journey> outbound, List<Journey> inbound) { }

    private static final double MAX_ROAD_KM = 450;
    /** Buses have no toilet and little room to move, so families and older people take them for short rides only. */
    private static final int CALM_BUS_MINUTES = 5 * 60;
    private static final int LATEST_RETURN_SEARCH_DAYS = 3;
    /** What it is worth to one person, in rupees, to be in bed an hour earlier or longer. */
    private static final int NIGHT_HOUR_COST = 500;
    /** More than any trip costs: what people chose themselves always wins. */
    private static final double IGNORED_CHOICE = 1e9;
    /** A train that runs once a week probably does not run on the day of the trip. */
    private static final int NOT_DAILY = 4000;
    /** Only if there is no other way. */
    private static final double HARD_RIDE = 1e6;

    private final TransportProvider flights;
    private final TransportProvider trains;
    private final TransportProvider buses;
    private final CabProvider cabs;
    private final RouteService routes;
    private final Seasons seasons;

    JourneyPlanner(TransportProvider flightProvider, TransportProvider trainProvider,
            TransportProvider busProvider, CabProvider cabs, RouteService routes, Seasons seasons) {
        this.flights = flightProvider;
        this.trains = trainProvider;
        this.buses = busProvider;
        this.cabs = cabs;
        this.routes = routes;
        this.seasons = seasons;
    }

    Journeys search(PlanRequest request, Point home, Point destination) {
        List<Journey> outbound = search(request, home, destination, request.startDate()).stream()
                .filter(journey -> !leaveBy(journey, home).isBefore(request.startDate().atStartOfDay()))
                .toList();

        // Long train rides mean leaving a day or more before the trip ends.
        List<Journey> inbound = new ArrayList<>();
        for (int back = 0; back <= LATEST_RETURN_SEARCH_DAYS; back++) {
            LocalDate date = request.endDate().minusDays(back);
            if (date.isAfter(request.startDate())) {
                search(request, destination, home, date).stream()
                        .filter(journey -> !arriveAt(journey, home).toLocalDate().isAfter(request.endDate()))
                        .forEach(inbound::add);
            }
        }
        return new Journeys(outbound, inbound);
    }

    Optional<RoundTrip> plan(PlanRequest request, Journeys found, Point home, Point destination) {
        Choices choices = request.choices();
        List<Journey> outbound = choices.hasOwnWayThere()
                ? List.of(Journey.own(choices.arrival(request), destination))
                : candidates(request, found.outbound(), choices.outbound());
        List<Journey> inbound = choices.hasOwnWayBack()
                ? List.of(Journey.own(choices.departure(request), destination))
                : candidates(request, found.inbound(), choices.inbound());
        return outbound.stream().flatMap(out -> inbound.stream().map(in -> new RoundTrip(out, in)))
                .filter(trip -> staysOvernight(trip.outbound(), trip.inbound()))
                .min(Comparator.comparingDouble(trip -> score(request, trip, home, destination)));
    }

    /** What fits the wishes, and what was chosen by hand even if it does not. */
    private static List<Journey> candidates(PlanRequest request, List<Journey> journeys, String choice) {
        return journeys.stream()
                .filter(journey -> journey.key().equals(choice) || fitsWishes(request, journey, journeys)).toList();
    }

    private static boolean fitsWishes(PlanRequest request, Journey journey, List<Journey> all) {
        Transport wanted = request.transport();
        return switch (journey.offer().type()) {
            case FLIGHT -> wanted == Transport.ANY || wanted == Transport.FLIGHT;
            case TRAIN -> (wanted == Transport.ANY || wanted == Transport.TRAIN)
                    && (request.comfort() == Comfort.BUDGET
                            || !journey.offer().text("travelClass").startsWith("Sleeper"));
            case BUS -> (wanted == Transport.ANY || wanted == Transport.BUS)
                    && (request.comfort() == Comfort.BUDGET || journey.offer().text("travelClass").startsWith("AC"));
            default -> (wanted == Transport.ANY || wanted == Transport.ROAD)
                    && journey.offer().equals(pick(all.stream().filter(other -> other.byRoad()
                            && other.departure().equals(journey.departure())).map(Journey::offer).toList(),
                            request.comfort()));
        };
    }

    private static double hardRide(PlanRequest request, Journey journey) {
        if (journey.isOwn() || journey.offer().type() != OfferType.BUS || request.transport() == Transport.BUS) {
            return 0;
        }
        Needs needs = request.needs();
        boolean isLong = ChronoUnit.MINUTES.between(journey.departure(), journey.arrival()) > CALM_BUS_MINUTES;
        return needs.walking() == Needs.Walking.WHEELCHAIR || needs.wantsCalmDays() && isLong ? HARD_RIDE : 0;
    }

    private static int notDaily(Journey journey) {
        return !journey.isOwn() && "false".equals(journey.offer().text("daily")) ? NOT_DAILY : 0;
    }

    static boolean staysOvernight(Journey out, Journey in) {
        return in.departure().toLocalDate().isAfter(out.arrival().toLocalDate());
    }

    /** What a trip costs in money, time and sleep. The lowest is the best. */
    static double score(PlanRequest request, RoundTrip trip, Point home, Point destination) {
        Journey out = trip.outbound();
        Journey in = trip.inbound();
        // Time not spent at the destination counts as lost, whichever leg causes it.
        double score = cost(out, home, destination, request) + cost(in, destination, home, request)
                - hours(out.arrival(), in.departure()) * hourValue(request.comfort()) * request.travelers() * 0.5;
        if (!out.isOwn()) {
            score += atNight(request, leaveBy(out, home), arriveAt(out, destination));
        }
        if (!in.isOwn()) {
            score += atNight(request, leaveBy(in, destination), arriveAt(in, home));
        }
        score += hardRide(request, out) + hardRide(request, in) + notDaily(out) + notDaily(in);
        return score + ignored(request.choices().outbound(), out) + ignored(request.choices().inbound(), in);
    }

    private static double ignored(String choice, Journey journey) {
        return choice == null || choice.equals(journey.key()) ? 0 : IGNORED_CHOICE;
    }

    /** From one front door to the other. */
    static long doorToDoorMinutes(Journey journey, Point start, Point end) {
        LocalDateTime leave = journey.byRoad() ? journey.departure() : journey.departure().minusMinutes(
                journey.bufferMinutes() + RouteService.estimate(start, journey.from()).minutes());
        return ChronoUnit.MINUTES.between(leave, arriveAt(journey, end));
    }

    /** Small children and older people should not have to leave before six or arrive after ten at night. */
    private static double atNight(PlanRequest request, LocalDateTime leave, LocalDateTime arrive) {
        return request.needs().wantsCalmDays()
                ? (hoursIntoTheNight(leave) + hoursIntoTheNight(arrive)) * NIGHT_HOUR_COST * request.travelers() : 0;
    }

    /** 23:00 and 05:00 are bad, 02:00 is worse. */
    private static double hoursIntoTheNight(LocalDateTime time) {
        double hour = time.getHour() + time.getMinute() / 60.0;
        return hour >= 22 ? hour - 22 : Math.max(0, Math.min(hour + 2, 6 - hour));
    }

    private List<Journey> search(PlanRequest request, Point from, Point to, LocalDate date) {
        List<Journey> results = new ArrayList<>();
        flights.search(from, to, date, request.party()).forEach(offer -> results.add(scheduled(offer)));
        trains.search(from, to, date, request.party()).forEach(offer -> results.add(scheduled(offer)));
        buses.search(from, to, date, request.party()).forEach(offer -> results.add(scheduled(offer)));
        if (RouteService.estimate(from, to).distanceKm() <= MAX_ROAD_KM) {
            Route route = routes.drive(from, to);
            LocalDateTime departure = date.atTime(8, 0);
            LocalDateTime arrival = departure.plusMinutes(Math.round(route.minutes() * 1.15));
            cabs.search(route.distanceKm(), request.travelers(), departure)
                    .forEach(cab -> results.add(new Journey(cab, departure, arrival, from, to)));
        }
        return results.stream().filter(journey -> isOpen(journey, from, to, date)).toList();
    }

    /** Whether the roads of the whole way are open, also those to and from the station or airport. */
    private boolean isOpen(Journey journey, Point start, Point end, LocalDate date) {
        return seasons.whyNoRoad(start, journey.from(), date).isEmpty()
                && seasons.whyNoRoad(journey.to(), end, date).isEmpty()
                && (journey.offer().type() == OfferType.FLIGHT
                        || seasons.whyNoRoad(journey.from(), journey.to(), date).isEmpty());
    }

    private static Journey scheduled(Offer offer) {
        return new Journey(offer, offer.time("departure"), offer.time("arrival"),
                new Point(offer.number("fromLatitude"), offer.number("fromLongitude")),
                new Point(offer.number("toLatitude"), offer.number("toLongitude")));
    }

    private static LocalDateTime leaveBy(Journey journey, Point start) {
        if (journey.byRoad()) {
            return journey.departure();
        }
        return journey.departure().minusMinutes(
                journey.bufferMinutes() + RouteService.estimate(start, journey.from()).minutes() + 60L);
    }

    private static LocalDateTime arriveAt(Journey journey, Point end) {
        return journey.byRoad() ? journey.arrival()
                : journey.arrival().plusMinutes(45L + RouteService.estimate(journey.to(), end).minutes());
    }

    private static double cost(Journey journey, Point start, Point end, PlanRequest request) {
        if (journey.isOwn()) {
            return 0;
        }
        double transferKm = 0;
        double transferHours = 0;
        if (!journey.byRoad()) {
            Route before = RouteService.estimate(start, journey.from());
            Route after = RouteService.estimate(journey.to(), end);
            transferKm = before.distanceKm() + after.distanceKm();
            transferHours = (before.minutes() + after.minutes() + journey.bufferMinutes()) / 60.0;
        }
        double vehicles = Math.ceil(request.travelers() / 4.0);
        return journey.offer().price().doubleValue() + transferKm * 15 * vehicles
                + (hours(journey.departure(), journey.arrival()) + transferHours)
                        * hourValue(request.comfort()) * request.travelers();
    }

    /** What an hour of travel is worth to one person, in rupees. */
    private static double hourValue(Comfort comfort) {
        return switch (comfort) {
            case BUDGET -> 40;
            case STANDARD -> 130;
            case PREMIUM -> 400;
        };
    }

    private static double hours(LocalDateTime from, LocalDateTime to) {
        return java.time.Duration.between(from, to).toMinutes() / 60.0;
    }

    /** Cheapest, middle or best of a list of similar offers. */
    static Offer pick(List<Offer> offers, Comfort comfort) {
        List<Offer> sorted = offers.stream().sorted(Comparator.comparing(Offer::price)).toList();
        if (sorted.isEmpty()) {
            throw new IllegalArgumentException("No options are available for part of this trip");
        }
        return switch (comfort) {
            case BUDGET -> sorted.getFirst();
            case STANDARD -> sorted.get(sorted.size() / 2);
            case PREMIUM -> sorted.getLast();
        };
    }
}
