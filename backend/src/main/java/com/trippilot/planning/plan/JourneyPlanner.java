package com.trippilot.planning.plan;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.trippilot.places.Point;
import com.trippilot.places.RouteService;
import com.trippilot.places.RouteService.Route;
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

        boolean byRoad() {
            return offer.type() == OfferType.CAB;
        }

        /** How long before departure to be at the airport or station. */
        int bufferMinutes() {
            return switch (offer.type()) {
                case FLIGHT -> 120;
                case TRAIN -> 45;
                default -> 0;
            };
        }
    }

    record RoundTrip(Journey outbound, Journey inbound) { }

    private static final double MAX_ROAD_KM = 450;
    private static final int LATEST_RETURN_SEARCH_DAYS = 3;
    /** What it is worth to one person, in rupees, to be in bed an hour earlier or longer. */
    private static final int NIGHT_HOUR_COST = 500;

    private final TransportProvider flights;
    private final TransportProvider trains;
    private final CabProvider cabs;
    private final RouteService routes;

    JourneyPlanner(TransportProvider flightProvider, TransportProvider trainProvider,
            CabProvider cabs, RouteService routes) {
        this.flights = flightProvider;
        this.trains = trainProvider;
        this.cabs = cabs;
        this.routes = routes;
    }

    Optional<RoundTrip> plan(PlanRequest request, Point home, Point destination) {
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

        RoundTrip best = null;
        double bestScore = Double.MAX_VALUE;
        for (Journey out : outbound) {
            for (Journey in : inbound) {
                boolean staysOvernight = in.departure().toLocalDate().isAfter(out.arrival().toLocalDate());
                if (staysOvernight) {
                    // Time not spent at the destination counts as lost, whichever leg causes it.
                    double score = cost(out, home, destination, request) + cost(in, destination, home, request)
                            - hours(out.arrival(), in.departure()) * hourValue(request.comfort())
                                    * request.travelers() * 0.5
                            + atNight(request, leaveBy(out, home), arriveAt(out, destination))
                            + atNight(request, leaveBy(in, destination), arriveAt(in, home));
                    if (score < bestScore) {
                        bestScore = score;
                        best = new RoundTrip(out, in);
                    }
                }
            }
        }
        return Optional.ofNullable(best);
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
        Transport wanted = request.transport();
        if (wanted == Transport.ANY || wanted == Transport.FLIGHT) {
            flights.search(from, to, date, request.party()).forEach(offer -> results.add(scheduled(offer)));
        }
        if (wanted == Transport.ANY || wanted == Transport.TRAIN) {
            trains.search(from, to, date, request.party()).stream()
                    .filter(offer -> request.comfort() == Comfort.BUDGET
                            || !offer.text("travelClass").startsWith("Sleeper"))
                    .forEach(offer -> results.add(scheduled(offer)));
        }
        if (wanted == Transport.ANY || wanted == Transport.ROAD) {
            Route route = RouteService.estimate(from, to);
            if (route.distanceKm() <= MAX_ROAD_KM) {
                Route actual = routes.drive(from, to);
                LocalDateTime departure = date.atTime(8, 0);
                Offer cab = pick(cabs.search(actual.distanceKm(), request.travelers(), departure),
                        request.comfort());
                results.add(new Journey(cab, departure,
                        departure.plusMinutes(Math.round(actual.minutes() * 1.15)), from, to));
            }
        }
        return results;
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
