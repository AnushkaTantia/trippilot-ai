package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.trippilot.places.OpeningHours;
import com.trippilot.places.Place;
import com.trippilot.places.Point;
import com.trippilot.places.RouteService;
import com.trippilot.places.VisitInfo;
import com.trippilot.places.VisitInfo.Source;
import com.trippilot.places.Walk;
import com.trippilot.planning.plan.Choices.Skip;
import com.trippilot.planning.plan.Needs.Walking;
import com.trippilot.planning.plan.TripPlan.Category;
import com.trippilot.planning.plan.TripPlan.CostSource;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;
import com.trippilot.travel.CabProvider;
import com.trippilot.travel.Offer;
import com.trippilot.travel.Party;
import com.trippilot.travel.TableProvider;

/** Fills the days between check-in and the way home: which sight on which day, and at what time. */
@Component
class SightseeingPlanner {

    static final LocalTime DAY_START = LocalTime.of(9, 30);
    private static final LocalTime DAY_END = LocalTime.of(18, 30);
    static final LocalTime EARLIEST_LUNCH = LocalTime.of(12, 0);
    private static final LocalTime LUNCH = LocalTime.of(12, 45);
    private static final LocalTime LATEST_LUNCH = LocalTime.of(15, 0);
    private static final LocalTime DINNER = LocalTime.of(19, 30);
    private static final int VISIT_MINUTES = 90;
    static final int MEAL_MINUTES = 60;
    private static final int REST_MINUTES = 60;
    private static final LocalTime CALM_DAY_END = LocalTime.of(17, 30);
    private static final LocalTime EARLY_DINNER = LocalTime.of(19, 0);
    /** Until then, a meal is a lunch. */
    private static final LocalTime LUNCH_ENDS = LocalTime.of(16, 0);
    /** Nobody wants to stand in front of a closed gate for longer than this in the morning. */
    private static final int LONGEST_WAIT_MINUTES = 60;
    private static final int UNKNOWN_FEE = 50;
    private static final int BABY = 3;
    private static final int SMALL_EATER = 12;
    private static final int FAMOUS_SIGHTS = 3;

    record Result(List<Item> items, List<String> warnings) { }

    /** A visit that fits: the place is open, and there is time to get back to the hotel. */
    private record Stop(Place place, double kilometres, LocalDateTime lunch, LocalDateTime arrival,
            LocalDateTime start, LocalDateTime end) {

        private boolean isWithoutLongWait() {
            return !start.isAfter(arrival.plusMinutes(LONGEST_WAIT_MINUTES));
        }
    }

    private final CabProvider cabs;
    private final TableProvider tables;

    SightseeingPlanner(CabProvider cabs, TableProvider tables) {
        this.cabs = cabs;
        this.tables = tables;
    }

    /** @param sights the best ones first */
    Result plan(PlanRequest request, List<Place> sights, List<Place> restaurants, Place hotel,
            LocalDateTime from, LocalDateTime until) {
        if (request.choices().hasOwnDays()) {
            return new OwnDays(this, request, sights, restaurants, hotel, from, until).plan();
        }
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate date = from.toLocalDate(); !date.isAfter(until.toLocalDate()); date = date.plusDays(1)) {
            dates.add(date);
        }
        List<LocalDate> sightseeingDates = dates.stream().filter(date -> !later(date.atTime(DAY_START), from)
                .plusMinutes(VISIT_MINUTES).isAfter(earlier(date.atTime(endOfDay(request)), until))).toList();
        List<Place> remaining = new ArrayList<>(sights.stream()
                .filter(place -> sightseeingDates.stream().anyMatch(date -> isOpen(place, date))).toList());
        List<Item> items = new ArrayList<>();

        int daysLeft = sightseeingDates.size();
        int dinner = 0;
        for (LocalDate date : dates) {
            if (sightseeingDates.contains(date)) {
                items.addAll(day(request, hotel, later(date.atTime(DAY_START), from),
                        earlier(date.atTime(endOfDay(request)), until), remaining, daysLeft--));
            }
            LocalDateTime dinnerTime = date.atTime(dinnerTime(request));
            boolean isFreeForDinner = !dinnerTime.isBefore(from)
                    && !dinnerTime.plusMinutes(MEAL_MINUTES).isAfter(until);
            if (isFreeForDinner && !restaurants.isEmpty() && !request.choices().skips(Skip.FOOD)) {
                items.add(mealAt(request, restaurants.get(dinner++ % restaurants.size()), dinnerTime, MEAL_MINUTES));
            }
        }
        return new Result(items, sightseeingDates.isEmpty() ? List.of()
                : closedSights(request, sights, remaining, items));
    }

    private static LocalTime endOfDay(PlanRequest request) {
        return request.needs().wantsCalmDays() ? CALM_DAY_END : DAY_END;
    }

    static LocalTime dinnerTime(PlanRequest request) {
        return request.needs().hasSmallChild() ? EARLY_DINNER : DINNER;
    }

    static int lunchMinutes(PlanRequest request) {
        return request.needs().wantsCalmDays() ? MEAL_MINUTES + REST_MINUTES : MEAL_MINUTES;
    }

    /** People come for the famous sights, so they should know why one is missing. */
    private static List<String> closedSights(PlanRequest request, List<Place> sights, List<Place> open,
            List<Item> items) {
        Set<Place> possible = new HashSet<>(open);
        items.forEach(item -> possible.add(item.place()));
        return Stream.concat(sights.stream().limit(FAMOUS_SIGHTS),
                        sights.stream().filter(place -> isWanted(request, place)))
                .distinct().filter(place -> !possible.contains(place))
                .map(place -> place.name() + " is closed on the days you are there, so it is not in this plan.")
                .toList();
    }

    private static boolean isWanted(PlanRequest request, Place place) {
        return request.includePlaceIds().contains(place.id());
    }

    private static boolean isOpen(Place place, LocalDate date) {
        return openingHours(place).map(hours -> hours.isOpen(date)).orElse(true);
    }

    static Optional<OpeningHours> openingHours(Place place) {
        return Optional.ofNullable(place.visit()).flatMap(VisitInfo::openingHours);
    }

    /**
     * Starts with the best known sight that is open, so that nobody goes home without having seen it. Goes on
     * to the one that can be reached soonest. Only as many sights are considered as the trip has room for:
     * otherwise a small one on the way would push out a famous one.
     */
    private List<Item> day(PlanRequest request, Place hotel, LocalDateTime start, LocalDateTime end,
            List<Place> remaining, int daysLeft) {
        List<Item> visits = new ArrayList<>();
        Set<String> tickets = new HashSet<>();
        Point here = hotel.point();
        LocalDateTime time = start;
        double kilometres = 0;
        boolean isLunchDone = !start.toLocalTime().isBefore(LATEST_LUNCH);

        for (int visit = 0; visit < request.visitsPerDay(); visit++) {
            int room = request.visitsPerDay() * daysLeft - visit;
            Optional<Stop> next = next(request, remaining, room, here, hotel, time, end, isLunchDone, visit == 0);
            if (next.isEmpty()) {
                break;
            }
            Stop stop = next.get();
            if (stop.lunch() != null) {
                visits.add(mealNearby(request, stop.lunch(), lunchMinutes(request)));
                isLunchDone = true;
            }
            remaining.remove(stop.place());
            visits.add(visit(request, stop.place(), stop.start(), stop.end(), tickets));
            time = stop.end();
            kilometres += stop.kilometres();
            here = stop.place().point();
        }
        if (visits.isEmpty()) {
            return visits;
        }
        LocalDateTime lunch = later(time, start.toLocalDate().atTime(EARLIEST_LUNCH));
        if (!isLunchDone && !lunch.plusMinutes(lunchMinutes(request)).isAfter(end)) {
            visits.add(mealNearby(request, lunch, lunchMinutes(request)));
        }
        if (request.choices().skips(Skip.CABS)) {
            return visits;
        }
        visits.addFirst(cabForTheDay(request, hotel, start,
                kilometres + RouteService.estimate(here, hotel.point()).distanceKm()));
        return visits;
    }

    Item cabForTheDay(PlanRequest request, Place hotel, LocalDateTime start, double kilometres) {
        Offer cab = JourneyPlanner.pick(cabs.search(kilometres, request.travelers(), start), request.comfort());
        // No end time: the cab stays with you, so it overlaps the visits on purpose.
        return new Item(ItemType.CAB, Category.LOCAL_TRAVEL, "Cab for the day",
                "%s, about %.0f km".formatted(cab.title(), kilometres), start, null, hotel,
                cab.price(), CostSource.PROVIDER, cab);
    }

    private static Optional<Stop> next(PlanRequest request, List<Place> remaining, int room, Point here,
            Place hotel, LocalDateTime time, LocalDateTime end, boolean isLunchDone, boolean isFirst) {
        List<Stop> possible = remaining.stream()
                .flatMap(place -> stop(place, here, hotel, time, end, isLunchDone, lunchMinutes(request)).stream()).toList();
        if (isFirst) {
            // For a place that somebody asked for, a free hour more in the morning is fine.
            Optional<Stop> best = possible.stream().filter(stop -> stop.isWithoutLongWait()
                    || isWanted(request, stop.place()) && stop.start().toLocalTime().isBefore(LUNCH)).findFirst();
            if (best.isPresent()) {
                return best;
            }
        }
        Set<Place> shortlist = new HashSet<>(remaining.subList(0, Math.min(remaining.size(), room)));
        Comparator<Stop> soonest = Comparator.comparing(Stop::start).thenComparing(Stop::kilometres);
        return Stream.<List<Stop>>of(
                        possible.stream().filter(stop -> isWanted(request, stop.place())).toList(),
                        possible.stream().filter(stop -> shortlist.contains(stop.place())).toList(),
                        possible)
                .filter(stops -> !stops.isEmpty()).findFirst().flatMap(stops -> stops.stream().min(soonest));
    }

    private static Optional<Stop> stop(Place place, Point here, Place hotel, LocalDateTime time,
            LocalDateTime end, boolean isLunchDone, int lunchMinutes) {
        RouteService.Route route = RouteService.estimate(here, place.point());
        int minutes = minutesAt(place);
        LocalDateTime lunch = null;
        LocalDateTime arrival = time.plusMinutes(route.minutes());
        Optional<LocalDateTime> start = startOfVisit(place, arrival, minutes);
        if (!isLunchDone && start.isPresent() && !start.get().toLocalTime().isBefore(LUNCH)) {
            lunch = later(time, time.toLocalDate().atTime(EARLIEST_LUNCH));
            arrival = lunch.plusMinutes(lunchMinutes + route.minutes());
            start = startOfVisit(place, arrival, minutes);
        }
        if (start.isEmpty()) {
            return Optional.empty();
        }
        LocalDateTime leave = start.get().plusMinutes(minutes);
        long wayBack = RouteService.estimate(place.point(), hotel.point()).minutes();
        return leave.plusMinutes(wayBack).isAfter(end) ? Optional.empty()
                : Optional.of(new Stop(place, route.distanceKm(), lunch, arrival, start.get(), leave));
    }

    static int minutesAt(Place place) {
        return place.visit() == null || place.visit().minutes() == null ? VISIT_MINUTES : place.visit().minutes();
    }

    /** The first moment after the arrival from which the whole visit fits into the opening hours. */
    static Optional<LocalDateTime> startOfVisit(Place place, LocalDateTime arrival, int minutes) {
        Optional<OpeningHours> hours = openingHours(place);
        if (hours.isEmpty()) {
            return Optional.of(arrival);
        }
        LocalDate date = arrival.toLocalDate();
        return hours.get().on(date).stream()
                .filter(period -> !later(arrival, date.atTime(period.from())).plusMinutes(minutes)
                        .isAfter(date.atTime(period.to())))
                .map(period -> later(arrival, date.atTime(period.from()))).findFirst();
    }

    /** @param tickets what was bought already on this day */
    Item visit(PlanRequest request, Place place, LocalDateTime start, LocalDateTime end, Set<String> tickets) {
        LocalDate date = start.toLocalDate();
        VisitInfo info = place.visit() == null ? null : place.visit().on(date);
        boolean isPaid = info != null && info.ticket() != null && !tickets.add(info.ticket());
        int fee = isPaid ? 0 : info == null || info.fee() == null ? UNKNOWN_FEE : info.fee();
        String note = info == null ? "Entry fee is an estimate." : info.describe(date, isPaid);
        CostSource source = fee == 0 ? CostSource.NONE
                : info != null && info.fee() != null && info.source() == Source.CHECKED ? CostSource.CHECKED
                : CostSource.ESTIMATE;
        return new Item(ItemType.VISIT, Category.ACTIVITIES, place.name(),
                note + familyNote(request, place, info, fee), start, end, place, fee(fee, info, request.party()), source, null);
    }

    private static BigDecimal fee(int fee, VisitInfo info, Party party) {
        int people = party.travelers() - party.youngerThan(ageOfFirstTicket(info));
        return BigDecimal.valueOf((long) fee * people).setScale(2);
    }

    private static int ageOfFirstTicket(VisitInfo info) {
        return (info == null ? VisitInfo.USUALLY_FREE : info).ageOfFirstTicket();
    }

    private static String familyNote(PlanRequest request, Place place, VisitInfo info, int fee) {
        List<String> parts = new ArrayList<>();
        int age = ageOfFirstTicket(info);
        if (fee > 0 && request.party().youngerThan(age) > 0) {
            parts.add("Children under %d go in free".formatted(age));
        }
        Walk walk = Walk.to(place);
        Walking walking = request.needs().walking();
        if (walk == Walk.STEPS || walk == Walk.HARD || walk != null && walking != Walking.NORMAL) {
            parts.add(walk.words());
        } else if (walk == null && walking == Walking.WHEELCHAIR) {
            parts.add("Ask before you go whether a wheelchair can get in");
        }
        return parts.isEmpty() ? "" : " " + String.join(". ", parts) + ".";
    }

    static Item event(String title, LocalDateTime start, LocalDateTime end) {
        return new Item(ItemType.EVENT, Category.ACTIVITIES, title, "You added this yourself.", start, end, null,
                BigDecimal.ZERO, CostSource.NONE, null);
    }

    /** A meal somewhere on the way. */
    Item mealNearby(PlanRequest request, LocalDateTime time, int minutes) {
        double perPerson = switch (request.comfort()) {
            case BUDGET -> 150;
            case STANDARD -> 300;
            case PREMIUM -> 700;
        };
        String rest = minutes > MEAL_MINUTES && request.needs().wantsCalmDays() ? " and a rest" : "";
        if (request.choices().skips(Skip.FOOD)) {
            return new Item(ItemType.MEAL, Category.FOOD, "Time for " + mealName(time).toLowerCase(Locale.ROOT) + rest,
                    "Not in the costs", time, time.plusMinutes(minutes), null, BigDecimal.ZERO,
                    CostSource.NONE, null);
        }
        return new Item(ItemType.MEAL, Category.FOOD, mealName(time) + " nearby" + rest,
                mealNote("Cost is an estimate", null, request), time, time.plusMinutes(minutes), null,
                mealCost(perPerson, request), CostSource.ESTIMATE, null);
    }

    private static String mealName(LocalDateTime time) {
        return time.toLocalTime().isBefore(LUNCH_ENDS) ? "Lunch" : "Dinner";
    }

    Item mealAt(PlanRequest request, Place restaurant, LocalDateTime time, int minutes) {
        Offer table = tables.search(List.of(restaurant), time, request.travelers()).getFirst();
        return new Item(ItemType.MEAL, Category.FOOD, mealName(time) + " at " + restaurant.name(),
                mealNote("You pay at the restaurant. Cost is an estimate", restaurant, request), time, time.plusMinutes(minutes),
                restaurant, mealCost(table.number("averageCostPerPerson"), request), CostSource.ESTIMATE, table);
    }

    private static String mealNote(String cost, Place restaurant, PlanRequest request) {
        String food = Restaurants.note(restaurant, request.needs());
        return food == null ? cost : food + ". " + cost;
    }

    /** Babies eat with their parents, and children eat half. */
    private static BigDecimal mealCost(double perPerson, PlanRequest request) {
        Party party = request.party();
        double portions = party.travelers() - (party.youngerThan(BABY) + party.youngerThan(SMALL_EATER)) / 2.0;
        return BigDecimal.valueOf(perPerson * portions).setScale(2, RoundingMode.HALF_UP);
    }

    static LocalDateTime later(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    static LocalDateTime earlier(LocalDateTime a, LocalDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
