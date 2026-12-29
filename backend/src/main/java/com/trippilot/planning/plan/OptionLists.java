package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.trippilot.booking.BookingSites;
import com.trippilot.places.Place;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.PlaceProvider;
import com.trippilot.places.Point;
import com.trippilot.places.Walk;
import com.trippilot.planning.plan.JourneyPlanner.Journey;
import com.trippilot.planning.plan.JourneyPlanner.Journeys;
import com.trippilot.planning.plan.JourneyPlanner.RoundTrip;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripOptions.Fare;
import com.trippilot.planning.plan.TripOptions.HotelOption;
import com.trippilot.planning.plan.TripOptions.JourneyOption;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;
import com.trippilot.travel.HotelProvider;
import com.trippilot.travel.Offer;
import com.trippilot.travel.OfferType;

/** Lists what fits one plan, so that people can choose for themselves. */
final class OptionLists {

    private static final int HOTELS = 20;

    private final PlanRequest request;
    private final TripPlan plan;
    private final HotelProvider hotels;
    private final JourneyPlanner journeys;
    private final PlaceProvider places;
    private final Point home;
    private final Point destination;

    OptionLists(PlanRequest request, TripPlan plan, HotelProvider hotels, JourneyPlanner journeys,
            PlaceProvider places) {
        this.request = request;
        this.plan = plan;
        this.hotels = hotels;
        this.journeys = journeys;
        this.places = places;
        this.home = plan.origin().point();
        this.destination = plan.destination().point();
    }

    TripOptions create() {
        Journeys found = journeys.search(request, home, destination);
        RoundTrip trip = journeys.plan(request, found, home, destination)
                .or(() -> journeys.plan(request.withTransport(Transport.ANY), found, home, destination))
                .orElseThrow(() -> new IllegalArgumentException(
                        "There is nothing to choose from for these dates. Add a day or two to your trip."));
        // Once one way is chosen by hand, the other one has to fit it.
        Collection<Journey> ways = request.choices().inbound() == null ? found.inbound() : List.of(trip.inbound());
        Collection<Journey> backs = request.choices().outbound() == null ? found.outbound() : List.of(trip.outbound());
        return new TripOptions(
                list(found.outbound().stream().filter(out -> ways.stream()
                        .anyMatch(in -> JourneyPlanner.staysOvernight(out, in))).toList(),
                        out -> new RoundTrip(out, trip.inbound()), home, destination),
                list(found.inbound().stream().filter(in -> backs.stream()
                        .anyMatch(out -> JourneyPlanner.staysOvernight(out, in))).toList(),
                        in -> new RoundTrip(trip.outbound(), in), destination, home),
                hotels(PlanAssembler.checkIn(request, trip), trip.inbound().departure().toLocalDate()));
    }

    private List<JourneyOption> list(List<Journey> found, Function<Journey, RoundTrip> trip, Point start, Point end) {
        Set<String> inPlan = plan.days().stream().flatMap(day -> day.items().stream())
                .filter(item -> item.type() == ItemType.TRAVEL && item.offer() != null)
                .map(item -> Journey.key(item.offer(), item.start())).collect(Collectors.toSet());
        PlanRequest withoutChoices = request.withChoices(Choices.NONE);

        record Same(OfferType type, LocalDateTime departure) { }
        Map<Same, List<Journey>> classes = found.stream()
                .sorted(Comparator.comparingDouble(journey ->
                        JourneyPlanner.score(withoutChoices, trip.apply(journey), home, destination)))
                .collect(Collectors.groupingBy(journey -> new Same(journey.offer().type(), journey.departure()),
                        LinkedHashMap::new, Collectors.toList()));
        return classes.values().stream().map(same -> option(same, inPlan, start, end))
                .sorted(Comparator.comparing(option -> option.fares().stream().noneMatch(Fare::chosen))).toList();
    }

    private JourneyOption option(List<Journey> classes, Set<String> inPlan, Point start, Point end) {
        Journey journey = classes.getFirst();
        Offer offer = journey.offer();
        boolean isOutbound = start.equals(home);
        String from = journey.byRoad() ? (isOutbound ? plan.origin() : plan.destination()).name() : offer.text("fromCity");
        String to = journey.byRoad() ? (isOutbound ? plan.destination() : plan.origin()).name() : offer.text("toCity");
        String priceUrl = offer.type() != OfferType.FLIGHT ? null : BookingSites.flights(from, to,
                journey.departure().toLocalDate(), request.party().adults(), request.needs().childAges().size());
        return new JourneyOption(offer.type(), from, to, journey.departure(), journey.arrival(),
                ChronoUnit.MINUTES.between(journey.departure(), journey.arrival()),
                JourneyPlanner.doorToDoorMinutes(journey, start, end), priceUrl, offer.trains(),
                offer.number("changes") == 0,
                classes.stream().sorted(Comparator.comparing(one -> one.offer().price()))
                        .map(one -> new Fare(one.key(), Journey.name(one.offer()), one.offer().price(),
                                one.offer().range(), inPlan.contains(one.key()))).toList());
    }

    /** The comfort of the plan first, and then the shortest way into town. */
    private List<HotelOption> hotels(LocalDate checkIn, LocalDate checkOut) {
        List<Place> found = places.findNearby(destination, PlaceKind.HOTEL, HOTELS);
        if (found.isEmpty()) {
            return List.of();
        }
        Map<String, Place> byId = found.stream().collect(Collectors.toMap(Place::id, place -> place, (a, b) -> a));
        Set<String> inPlan = plan.days().stream().flatMap(day -> day.items().stream())
                .filter(item -> item.type() == ItemType.STAY && item.offer() != null)
                .map(Item::place).map(Place::id).collect(Collectors.toSet());
        return hotels.search(found, checkIn, checkOut, request.party()).stream()
                .filter(room -> byId.containsKey(room.text("placeId")))
                .map(room -> hotel(room, byId.get(room.text("placeId")), checkIn, checkOut, inPlan))
                .sorted(Comparator.comparing((HotelOption hotel) -> !hotel.chosen())
                        .thenComparing(hotel -> hotel.comfort() != plan.comfort())
                        .thenComparing(HotelOption::kilometres)).toList();
    }

    private HotelOption hotel(Offer room, Place place, LocalDate checkIn, LocalDate checkOut, Set<String> inPlan) {
        int rooms = (int) room.number("rooms");
        return new HotelOption(place.id(), place.name(), Math.round(place.point().distanceTo(destination) * 10) / 10.0,
                Comfort.valueOf(room.text("comfort")), !"false".equals(room.text("levelKnown")), checkIn, checkOut,
                (int) room.number("nights"), rooms,
                room.price().divide(BigDecimal.valueOf(Math.max(1, room.number("nights"))), 2,
                        RoundingMode.HALF_UP),
                room.price(), room.range(), Walk.to(place) == Walk.STEP_FREE, place.hotel(),
                BookingSites.hotel(place.name(), plan.destination().name(), checkIn, checkOut, rooms,
                        request.party().adults(), request.needs().childAges()),
                BookingSites.mapOf(place.name(), plan.destination().name()),
                inPlan.contains(place.id()));
    }
}
