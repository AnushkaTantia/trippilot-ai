package com.trippilot.planning.plan;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.trippilot.places.Daylight;
import com.trippilot.places.OpeningHours.Period;
import com.trippilot.places.Place;
import com.trippilot.places.Point;
import com.trippilot.places.RouteService;
import com.trippilot.places.RouteService.Route;
import com.trippilot.planning.plan.Choices.Skip;
import com.trippilot.planning.plan.DayPlan.Kind;
import com.trippilot.planning.plan.DayPlan.Stop;
import com.trippilot.planning.plan.TripPlan.Item;

/**
 * Follows the days that people arranged by hand, in their order. It only works out the times, and says what
 * is not possible.
 */
final class OwnDays {

    private static final int EVENT_MINUTES = 60;
    private static final String NO_ROOM = "Move it to another day, or take something out.";

    private final SightseeingPlanner planner;
    private final PlanRequest request;
    private final Map<String, Place> sights;
    private final Map<String, Place> restaurants;
    private final List<Place> nearestRestaurants;
    private final Place hotel;
    private final LocalDateTime from;
    private final LocalDateTime until;
    private final List<Item> items = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    OwnDays(SightseeingPlanner planner, PlanRequest request, List<Place> sights, List<Place> restaurants, Place hotel,
            LocalDateTime from, LocalDateTime until) {
        this.planner = planner;
        this.request = request;
        this.sights = byId(sights);
        this.restaurants = byId(restaurants);
        this.nearestRestaurants = restaurants;
        this.hotel = hotel;
        this.from = from;
        this.until = until;
    }

    private static Map<String, Place> byId(List<Place> places) {
        return places.stream().collect(Collectors.toMap(Place::id, Function.identity(), (first, second) -> first));
    }

    SightseeingPlanner.Result plan() {
        request.choices().days().stream().sorted(Comparator.comparing(DayPlan::date)).forEach(this::day);
        return new SightseeingPlanner.Result(items, warnings);
    }

    /** What did not fit on a day, for people who have just changed it. */
    static Optional<String> problemOn(LocalDate date, TripPlan plan) {
        String day = dayName(date, plan.request());
        return plan.warnings().stream().filter(text -> text.startsWith(day) && text.endsWith(NO_ROOM)).findFirst();
    }

    private static String dayName(LocalDate date, PlanRequest request) {
        return "Day %d: ".formatted(ChronoUnit.DAYS.between(request.startDate(), date) + 1);
    }

    private void day(DayPlan day) {
        LocalDate date = day.date();
        LocalDateTime earliest = SightseeingPlanner.later(date.atStartOfDay(), from);
        LocalDateTime time = SightseeingPlanner.later(date.atTime(SightseeingPlanner.DAY_START), from);
        LocalDateTime cabStart = time;
        Point here = hotel.point();
        double kilometres = 0;
        Set<String> tickets = new HashSet<>();
        List<Item> today = new ArrayList<>();

        for (Stop stop : day.stops()) {
            Place place = placeOf(stop);
            if (stop.kind() == Kind.VISIT && place == null) {
                warn(date, "we could not find %s any more, so it is not in this plan.".formatted(stop.title()));
                continue;
            }
            if (stop.kind() == Kind.DINNER && request.choices().skips(Skip.FOOD)) {
                continue;
            }
            // Somebody who wants to see the sun rise leaves the hotel before the usual time.
            LocalDateTime free = today.isEmpty() && stop.start() != null ? earliest : time;
            boolean isRide = stop.kind() == Kind.VISIT || place != null && stop.start() != null;
            Route route = isRide ? RouteService.estimate(here, place.point()) : null;
            LocalDateTime possible = isRide ? free.plusMinutes(route.minutes()) : free;
            int minutes = stop.minutes() == null ? usualMinutes(stop, place) : stop.minutes();
            LocalDateTime start = stop.start() == null ? usualStart(stop, place, possible, minutes)
                    : SightseeingPlanner.later(possible, date.atTime(stop.start()));
            LocalDateTime end = start.plusMinutes(minutes);
            if (!fits(date, stop, place, start, end)) {
                continue;
            }
            if (stop.start() != null && possible.isAfter(date.atTime(stop.start()))) {
                warn(date, "you cannot be at %s by %s. The plan says %s.".formatted(stop.title(), stop.start(),
                        start.toLocalTime()));
            }
            today.add(switch (stop.kind()) {
                case VISIT -> planner.visit(request, place, start, end, tickets);
                case LUNCH -> planner.mealNearby(request, start, minutes);
                case DINNER -> place == null ? planner.mealNearby(request, start, minutes)
                        : planner.mealAt(request, place, start, minutes);
                case EVENT -> SightseeingPlanner.event(stop.title(), start, end);
            });
            if (stop.kind() == Kind.VISIT) {
                checkHours(place, start, end);
            }
            if (isRide) {
                cabStart = kilometres == 0 ? SightseeingPlanner.earlier(cabStart, start.minusMinutes(route.minutes()))
                        : cabStart;
                kilometres += route.distanceKm();
                here = place.point();
            }
            time = end;
        }
        if (kilometres > 0 && !request.choices().skips(Skip.CABS)) {
            items.add(planner.cabForTheDay(request, hotel, cabStart,
                    kilometres + RouteService.estimate(here, hotel.point()).distanceKm()));
        }
        items.addAll(today);
    }

    private Place placeOf(Stop stop) {
        return switch (stop.kind()) {
            case VISIT -> sights.get(stop.placeId());
            case DINNER -> restaurants.getOrDefault(stop.placeId(),
                    nearestRestaurants.isEmpty() ? null : nearestRestaurants.getFirst());
            default -> null;
        };
    }

    private int usualMinutes(Stop stop, Place place) {
        return switch (stop.kind()) {
            case VISIT -> SightseeingPlanner.minutesAt(place);
            case LUNCH -> SightseeingPlanner.lunchMinutes(request);
            case DINNER -> SightseeingPlanner.MEAL_MINUTES;
            case EVENT -> EVENT_MINUTES;
        };
    }

    private LocalDateTime usualStart(Stop stop, Place place, LocalDateTime possible, int minutes) {
        LocalDate date = possible.toLocalDate();
        return switch (stop.kind()) {
            case VISIT -> SightseeingPlanner.startOfVisit(place, possible, minutes).orElse(possible);
            case LUNCH -> SightseeingPlanner.later(possible, date.atTime(SightseeingPlanner.EARLIEST_LUNCH));
            case DINNER -> SightseeingPlanner.later(possible, date.atTime(SightseeingPlanner.dinnerTime(request)));
            case EVENT -> possible;
        };
    }

    private boolean fits(LocalDate date, Stop stop, Place place, LocalDateTime start, LocalDateTime end) {
        String reason = null;
        if (date.isBefore(from.toLocalDate())) {
            reason = "you are still on the way";
        } else if (date.isAfter(until.toLocalDate())) {
            reason = "you are on the way home";
        } else if (date.equals(until.toLocalDate())) {
            long wayBack = stop.kind() == Kind.VISIT ? RouteService.estimate(place.point(), hotel.point()).minutes() : 0;
            if (end.plusMinutes(wayBack).isAfter(until)) {
                reason = "you have to be ready to leave at " + until.toLocalTime();
            }
        } else if (end.isAfter(date.plusDays(1).atStartOfDay())) {
            reason = "it would end after midnight";
        }
        if (reason != null) {
            warn(date, "%s does not fit, because %s. %s".formatted(stop.title(), reason, NO_ROOM));
        }
        return reason == null;
    }

    private void checkHours(Place place, LocalDateTime start, LocalDateTime end) {
        LocalDate date = start.toLocalDate();
        Daylight light = Daylight.at(place.point(), date);
        SightseeingPlanner.openingHours(place).ifPresent(hours -> {
            if (!hours.isOpen(date)) {
                warn(date, "%s is closed on this day (%s).".formatted(place.name(),
                        date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH)));
            } else if (hours.on(date).stream().map(period -> period.in(light)).noneMatch(period -> !start.isBefore(date.atTime(period.from()))
                    && !end.isAfter(endOf(date, period.to())))) {
                String sun = hours.on(date).stream().anyMatch(Period::followsTheSun)
                        ? " The sun rises at about %s and sets at about %s.".formatted(light.sunrise(), light.sunset())
                        : "";
                warn(date, "%s is not open all the time you want to be there. %s.%s"
                        .formatted(place.name(), hours.describe(date), sun));
            }
        });
    }

    /** "To 24:00" is kept as the last minute of the day. */
    private static LocalDateTime endOf(LocalDate date, LocalTime time) {
        return time.isBefore(LocalTime.of(23, 59)) ? date.atTime(time) : date.plusDays(1).atStartOfDay();
    }

    private void warn(LocalDate date, String text) {
        warnings.add(dayName(date, request) + text);
    }
}
