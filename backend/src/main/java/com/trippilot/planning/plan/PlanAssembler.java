package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;

import com.trippilot.places.Place;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.PlaceProvider;
import com.trippilot.places.Point;
import com.trippilot.places.RouteService;
import com.trippilot.places.RouteService.Route;
import com.trippilot.places.WeatherService;
import com.trippilot.places.WeatherService.DailyWeather;
import com.trippilot.planning.plan.JourneyPlanner.Journey;
import com.trippilot.planning.plan.JourneyPlanner.RoundTrip;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripPlan.Alternative;
import com.trippilot.planning.plan.TripPlan.Category;
import com.trippilot.planning.plan.TripPlan.CostSource;
import com.trippilot.planning.plan.TripPlan.Day;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;
import com.trippilot.travel.CabProvider;
import com.trippilot.travel.HotelProvider;
import com.trippilot.travel.Offer;
import com.trippilot.travel.TableProvider;

/**
 * Builds a door-to-door plan from real options. This is ordinary code, not AI: it guarantees that
 * timings fit, costs add up, and nothing is invented. The AI decides what to ask it for.
 */
@Service
public class PlanAssembler {

    private static final int MAX_DAYS = 14;
    private static final LocalTime SIGHTSEEING_START = LocalTime.of(9, 30);
    private static final LocalTime SIGHTSEEING_END = LocalTime.of(18, 30);
    private static final LocalTime LUNCH = LocalTime.of(12, 45);
    private static final LocalTime LATEST_LUNCH = LocalTime.of(15, 0);
    private static final LocalTime DINNER = LocalTime.of(19, 30);
    private static final int VISIT_MINUTES = 90;
    private static final int MEAL_MINUTES = 60;
    private static final int LEAVE_STATION_MINUTES = 30;
    private static final int FAR_KM = 25;
    private static final BigDecimal ENTRY_FEE_PER_PERSON = BigDecimal.valueOf(50);
    private static final DateTimeFormatter ARRIVAL =
            DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    /** Results that stay the same whichever comfort level is chosen. */
    private record Ingredients(Place home, Place destination, List<Place> hotels,
            List<Place> restaurants, List<Place> sights, Map<LocalDate, DailyWeather> weather,
            List<String> notes) { }

    private final PlaceProvider places;
    private final RouteService routes;
    private final WeatherService weather;
    private final JourneyPlanner journeys;
    private final HotelProvider hotels;
    private final CabProvider cabs;
    private final TableProvider tables;
    private final Clock clock;

    PlanAssembler(PlaceProvider places, RouteService routes, WeatherService weather,
            JourneyPlanner journeys, HotelProvider hotels, CabProvider cabs, TableProvider tables,
            Clock clock) {
        this.places = places;
        this.routes = routes;
        this.weather = weather;
        this.journeys = journeys;
        this.hotels = hotels;
        this.cabs = cabs;
        this.tables = tables;
        this.clock = clock;
    }

    /**
     * Uses the requested comfort level if it fits the budget, otherwise the best cheaper level that
     * does. If nothing fits, returns the cheapest plan and says so.
     */
    public TripPlan assemble(PlanRequest request) {
        return assemble(request, step -> { });
    }

    /** Says which step it is starting, because the first plan for a town can take a while. */
    public TripPlan assemble(PlanRequest request, Consumer<PlanStep> progress) {
        validate(request);
        Ingredients ingredients = gather(request, progress);

        Map<Comfort, TripPlan> plans = new EnumMap<>(Comfort.class);
        progress.accept(PlanStep.TRAVEL);
        for (Comfort comfort : Comfort.values()) {
            plans.put(comfort, build(request.withComfort(comfort), ingredients));
            if (plans.size() == 1) {
                // The journeys are found. The other levels compare the prices of the same ones.
                progress.accept(PlanStep.COSTS);
            }
        }

        TripPlan chosen = plans.get(request.comfort());
        for (int level = request.comfort().ordinal(); level >= 0 && !fits(chosen, request); level--) {
            chosen = plans.get(Comfort.values()[level]);
        }

        List<String> warnings = new ArrayList<>(chosen.warnings());
        if (!fits(chosen, request)) {
            warnings.addFirst("The cheapest plan we found costs ₹%s more than your budget."
                    .formatted(chosen.total().subtract(request.budget()).toPlainString()));
        } else if (chosen.comfort() != request.comfort()) {
            warnings.addFirst("%s options did not fit your budget, so this plan uses %s ones."
                    .formatted(label(request.comfort()), label(chosen.comfort()).toLowerCase(Locale.ROOT)));
        }

        Comfort chosenComfort = chosen.comfort();
        List<Alternative> alternatives = plans.values().stream()
                .filter(plan -> plan.comfort() != chosenComfort)
                .map(plan -> new Alternative(plan.comfort(), plan.total())).toList();

        return new TripPlan(chosen.title(), request, chosen.origin(), chosen.destination(),
                chosen.comfort(), chosen.days(), chosen.costs(), chosen.total(), chosen.currency(),
                alternatives, warnings);
    }

    private static boolean fits(TripPlan plan, PlanRequest request) {
        return request.budget() == null || plan.total().compareTo(request.budget()) <= 0;
    }

    private static String label(Comfort comfort) {
        return comfort.name().charAt(0) + comfort.name().substring(1).toLowerCase(Locale.ROOT);
    }

    private void validate(PlanRequest request) {
        if (request.startDate().isBefore(LocalDate.now(clock))) {
            throw new IllegalArgumentException("The trip cannot start in the past");
        }
        long nights = ChronoUnit.DAYS.between(request.startDate(), request.endDate());
        if (nights < 1) {
            throw new IllegalArgumentException("The trip must include at least one night");
        }
        if (nights >= MAX_DAYS) {
            throw new IllegalArgumentException("Trips can be at most " + MAX_DAYS + " days long");
        }
    }

    private Ingredients gather(PlanRequest request, Consumer<PlanStep> progress) {
        progress.accept(PlanStep.TOWNS);
        Place home = locate(request.origin());
        Place destination = locate(request.destination());
        if (home.point().distanceTo(destination.point()) < 15) {
            throw new IllegalArgumentException("%s and %s are too close for a trip. Choose a place farther away."
                    .formatted(home.name(), destination.name()));
        }
        progress.accept(PlanStep.HOTELS);
        List<Place> hotelPlaces = places.findNearby(destination.point(), PlaceKind.HOTEL, 20);
        if (hotelPlaces.isEmpty()) {
            throw new IllegalArgumentException("No hotels were found near " + destination.name());
        }
        progress.accept(PlanStep.SIGHTS);
        List<Place> sights = sights(request, destination);
        List<String> notes = new ArrayList<>();
        understood(request.origin(), home).ifPresent(notes::add);
        understood(request.destination(), destination).ifPresent(notes::add);
        if (sights.isEmpty()) {
            notes.add("We do not know the sights near %s yet, so your days there are free."
                    .formatted(destination.name()));
        }
        return new Ingredients(home, destination, hotelPlaces,
                places.findNearby(destination.point(), PlaceKind.RESTAURANT, 20), sights,
                weather.forecast(destination.point(), request.startDate(), request.endDate()), notes);
    }

    private Place locate(String text) {
        return places.findLocations(text).stream().findFirst().orElseThrow(() ->
                new IllegalArgumentException("We could not find \"" + text
                        + "\" in India. Check the spelling, or type the nearest big town."));
    }

    /** Tells people when we planned for a place with another name than they typed. */
    private static Optional<String> understood(String text, Place place) {
        return place.isCalled(text) ? Optional.empty() : Optional.of(
                "We understood \"%s\" as %s. If that is wrong, type the nearest big town instead."
                        .formatted(text.strip(), place.address().replace(", India", "")));
    }

    /** Places the user asked for come first, then one from each interest in turn. */
    private List<Place> sights(PlanRequest request, Place destination) {
        List<PlaceKind> kinds = new ArrayList<>(request.interests().stream()
                .filter(kind -> kind != PlaceKind.HOTEL && kind != PlaceKind.RESTAURANT).toList());
        if (!kinds.contains(PlaceKind.SIGHTS)) {
            kinds.add(PlaceKind.SIGHTS);
        }
        List<List<Place>> byKind = kinds.stream()
                .map(kind -> places.findNearby(destination.point(), kind, 40)).toList();

        List<Place> unique = new ArrayList<>();
        byKind.stream().flatMap(List::stream)
                .filter(place -> request.includePlaceIds().contains(place.id()))
                .forEach(place -> addOnce(place, unique));
        int longest = byKind.stream().mapToInt(List::size).max().orElse(0);
        for (int i = 0; i < longest; i++) {
            for (List<Place> list : byKind) {
                if (i < list.size() && !request.excludePlaceIds().contains(list.get(i).id())) {
                    addOnce(list.get(i), unique);
                }
            }
        }
        return List.copyOf(unique);
    }

    private static void addOnce(Place place, List<Place> unique) {
        if (unique.stream().noneMatch(known -> known.id().equals(place.id()) || known.isSameSightAs(place))) {
            unique.add(place);
        }
    }

    private TripPlan build(PlanRequest request, Ingredients found) {
        Point home = found.home().point();
        Point destination = found.destination().point();
        List<String> warnings = new ArrayList<>(found.notes());
        RoundTrip trip = journeys.plan(request, home, destination).orElseGet(() -> {
            RoundTrip other = journeys.plan(request.withTransport(Transport.ANY), home, destination)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "This journey needs more time. Add a day or two to your trip."));
            warnings.add("Going by %s does not fit this trip, so we chose another way to travel."
                    .formatted(request.transport().name().toLowerCase(Locale.ROOT)));
            return other;
        });
        List<Item> items = new ArrayList<>();

        // Arriving before 6 am needs the room from the night before.
        Journey out = trip.outbound();
        Journey back = trip.inbound();
        LocalDate checkIn = out.arrival().getHour() < 6 && out.arrival().toLocalDate().isAfter(request.startDate())
                ? out.arrival().toLocalDate().minusDays(1) : out.arrival().toLocalDate();
        LocalDate checkOut = back.departure().toLocalDate();
        Offer room = chooseHotel(hotels.search(found.hotels(), checkIn, checkOut, request.travelers()),
                request.comfort());
        Place hotel = found.hotels().stream()
                .filter(place -> place.id().equals(room.text("placeId"))).findFirst().orElseThrow();

        LocalDateTime atHotel = travelThere(request, found, out, hotel, items);
        if (!out.byRoad()) {
            farFromHub(found.home(), out.from(), hubName(out, "fromCity")).ifPresent(warnings::add);
            farFromHub(found.destination(), out.to(), hubName(out, "toCity")).ifPresent(warnings::add);
        }
        double toHotel = found.destination().point().distanceTo(hotel.point());
        if (toHotel > FAR_KM) {
            warnings.add("Your hotel is about %.0f km from %s, the nearest we found."
                    .formatted(toHotel, found.destination().name()));
        }
        items.add(new Item(ItemType.STAY, Category.STAY, "Check in at " + hotel.name(),
                "%.0f nights, %.0f room(s)".formatted(room.number("nights"), room.number("rooms")),
                atHotel, atHotel.plusMinutes(30), hotel, room.price(), CostSource.PROVIDER, room));
        if (atHotel.getHour() < 12 && checkIn.equals(atHotel.toLocalDate())) {
            warnings.add("You arrive before noon. Ask the hotel for early check-in.");
        }

        LocalDateTime leaveHotel = travelBack(request, found, back, hotel, items);
        sightseeing(request, found, hotel, atHotel.plusMinutes(60), leaveHotel.minusMinutes(45), items);

        items.sort(Comparator.comparing(Item::start));
        Map<Category, BigDecimal> costs = new EnumMap<>(Category.class);
        items.forEach(item -> costs.merge(item.category(), item.cost(), BigDecimal::add));
        BigDecimal total = costs.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        return new TripPlan(
                "%s to %s, %d days".formatted(found.home().name(), found.destination().name(),
                        ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1),
                request, found.home(), found.destination(), request.comfort(),
                days(request, found, items), costs, total, "INR", List.of(), warnings);
    }

    private static Optional<String> farFromHub(Place place, Point hub, String name) {
        double kilometres = RouteService.estimate(place.point(), hub).distanceKm();
        return kilometres < FAR_KM ? Optional.empty() : Optional.of(
                "We chose %s for %s, about %.0f km away. The cab is included."
                        .formatted(name, place.name(), kilometres));
    }

    private static Offer chooseHotel(List<Offer> rooms, Comfort comfort) {
        List<Offer> matching = rooms.stream()
                .filter(room -> comfort.name().equals(room.text("comfort"))).toList();
        // The cheapest premium room is still premium, so there is no need to take the dearest one.
        return matching.isEmpty() ? JourneyPlanner.pick(rooms, comfort)
                : JourneyPlanner.pick(matching, comfort == Comfort.STANDARD ? comfort : Comfort.BUDGET);
    }

    private LocalDateTime travelThere(PlanRequest request, Ingredients found, Journey out, Place hotel,
            List<Item> items) {
        if (out.byRoad()) {
            items.add(mainLeg(out, found.home().name(), found.destination().name()));
            return out.arrival();
        }
        String hub = hubName(out, "toCity");
        Route toHub = routes.drive(found.home().point(), out.from());
        LocalDateTime pickup = out.departure().minusMinutes(out.bufferMinutes() + toHub.minutes());
        LocalDateTime tripStart = request.startDate().atStartOfDay();
        items.add(cab(request, "Cab to " + hubName(out, "fromCity"),
                pickup.isBefore(tripStart) ? tripStart : pickup, toHub, found.home(), Category.TRANSPORT));
        items.add(mainLeg(out, null, null));
        Route toHotel = routes.drive(out.to(), hotel.point());
        LocalDateTime leaveHub = out.arrival().plusMinutes(LEAVE_STATION_MINUTES);
        items.add(cab(request, "Cab from " + hub + " to your hotel", leaveHub, toHotel, hotel,
                Category.TRANSPORT));
        return leaveHub.plusMinutes(toHotel.minutes());
    }

    private LocalDateTime travelBack(PlanRequest request, Ingredients found, Journey back, Place hotel,
            List<Item> items) {
        if (back.byRoad()) {
            items.add(mainLeg(back, found.destination().name(), found.home().name()));
            return back.departure();
        }
        Route toHub = routes.drive(hotel.point(), back.from());
        LocalDateTime pickup = back.departure().minusMinutes(back.bufferMinutes() + toHub.minutes());
        items.add(cab(request, "Cab to " + hubName(back, "fromCity"), pickup, toHub, hotel,
                Category.TRANSPORT));
        items.add(mainLeg(back, null, null));
        items.add(cab(request, "Cab home", back.arrival().plusMinutes(LEAVE_STATION_MINUTES),
                routes.drive(back.to(), found.home().point()), found.home(), Category.TRANSPORT));
        return pickup;
    }

    private static String hubName(Journey journey, String key) {
        return journey.offer().text(key) + switch (journey.offer().type()) {
            case FLIGHT -> " airport";
            default -> " station";
        };
    }

    private static Item mainLeg(Journey journey, String from, String to) {
        Offer offer = journey.offer();
        String title = journey.byRoad() ? "Drive from " + from + " to " + to : offer.title();
        // Times are examples until they come from a real timetable, so no train or flight number is shown.
        String note = (journey.byRoad() ? offer.title() : offer.text("travelClass"))
                + ". Arrives about " + ARRIVAL.format(journey.arrival());
        return new Item(ItemType.TRAVEL, Category.TRANSPORT, title, note, journey.departure(),
                journey.arrival(), null, offer.price(), CostSource.PROVIDER, offer);
    }

    private Item cab(PlanRequest request, String title, LocalDateTime pickup, Route route, Place place,
            Category category) {
        Offer offer = JourneyPlanner.pick(
                cabs.search(route.distanceKm(), request.travelers(), pickup), request.comfort());
        String note = "%s, %.0f km%s".formatted(offer.title(), route.distanceKm(),
                route.estimated() ? " (estimated distance)" : "");
        return new Item(ItemType.CAB, category, title, note, pickup,
                pickup.plusMinutes(route.minutes()), place, offer.price(), CostSource.PROVIDER, offer);
    }

    private void sightseeing(PlanRequest request, Ingredients found, Place hotel, LocalDateTime from,
            LocalDateTime until, List<Item> items) {
        List<Place> remaining = new ArrayList<>(found.sights());
        int dinner = 0;
        for (LocalDate date = from.toLocalDate(); !date.isAfter(until.toLocalDate()); date = date.plusDays(1)) {
            LocalDateTime start = later(date.atTime(SIGHTSEEING_START), from);
            LocalDateTime end = earlier(date.atTime(SIGHTSEEING_END), until);
            visits(request, hotel, start, end, remaining, items);

            LocalDateTime dinnerTime = date.atTime(DINNER);
            boolean freeForDinner = !dinnerTime.isBefore(from)
                    && !dinnerTime.plusMinutes(MEAL_MINUTES).isAfter(until);
            if (freeForDinner && !found.restaurants().isEmpty()) {
                Place restaurant = found.restaurants().get(dinner++ % found.restaurants().size());
                Offer table = tables.search(List.of(restaurant), dinnerTime, request.travelers()).getFirst();
                items.add(new Item(ItemType.MEAL, Category.FOOD, "Dinner at " + restaurant.name(),
                        "Table reserved free; you pay for food at the restaurant", dinnerTime,
                        dinnerTime.plusMinutes(MEAL_MINUTES), restaurant,
                        perPerson(table.number("averageCostPerPerson"), request), CostSource.ESTIMATE, table));
            }
        }
    }

    /**
     * Starts each day with the best known sight that is left, so that nobody goes home without having
     * seen it. Goes on to the nearest next place until the day's limit or closing time.
     */
    private void visits(PlanRequest request, Place hotel, LocalDateTime start, LocalDateTime end,
            List<Place> remaining, List<Item> items) {
        Point here = hotel.point();
        LocalDateTime time = start;
        double kilometres = 0;
        boolean lunchDone = !start.toLocalTime().isBefore(LATEST_LUNCH);
        List<Item> visits = new ArrayList<>();

        for (int visit = 0; visit < request.pace().visitsPerDay && !remaining.isEmpty(); visit++) {
            Place next = nextPlace(remaining, here, request);
            Place best = remaining.getFirst();
            if (visit == 0 && canVisit(best, hotel, start, end)) {
                next = best;
            }
            Route route = RouteService.estimate(here, next.point());
            LocalDateTime arrive = time.plusMinutes(route.minutes());
            if (!lunchDone && !arrive.toLocalTime().isBefore(LUNCH)) {
                if (time.plusMinutes(MEAL_MINUTES).isAfter(end)) {
                    break;
                }
                visits.add(lunch(request, time));
                lunchDone = true;
                arrive = arrive.plusMinutes(MEAL_MINUTES);
            }
            Route backToHotel = RouteService.estimate(next.point(), hotel.point());
            if (arrive.plusMinutes(VISIT_MINUTES + backToHotel.minutes()).isAfter(end)) {
                break;
            }
            remaining.remove(next);
            visits.add(new Item(ItemType.VISIT, Category.ACTIVITIES, next.name(),
                    "Entry fee is an estimate", arrive, arrive.plusMinutes(VISIT_MINUTES), next,
                    ENTRY_FEE_PER_PERSON.multiply(BigDecimal.valueOf(request.travelers())),
                    CostSource.ESTIMATE, null));
            time = arrive.plusMinutes(VISIT_MINUTES);
            kilometres += route.distanceKm();
            here = next.point();
        }

        if (visits.stream().noneMatch(item -> item.type() == ItemType.VISIT)) {
            return;
        }
        double total = kilometres + RouteService.estimate(here, hotel.point()).distanceKm();
        Offer dayCab = JourneyPlanner.pick(
                cabs.search(total, request.travelers(), start), request.comfort());
        // No end time: the cab stays with you, so it overlaps the visits on purpose.
        items.add(new Item(ItemType.CAB, Category.LOCAL_TRAVEL, "Cab for the day",
                "%s, about %.0f km".formatted(dayCab.title(), total), start, null, hotel,
                dayCab.price(), CostSource.PROVIDER, dayCab));
        items.addAll(visits);
    }

    private static boolean canVisit(Place place, Place hotel, LocalDateTime start, LocalDateTime end) {
        long drive = RouteService.estimate(hotel.point(), place.point()).minutes();
        return !start.plusMinutes(2 * drive + VISIT_MINUTES + MEAL_MINUTES).isAfter(end);
    }

    private static Place nextPlace(List<Place> remaining, Point here, PlanRequest request) {
        Comparator<Place> nearest = Comparator.comparingDouble(place -> here.distanceTo(place.point()));
        return remaining.stream()
                .filter(place -> request.includePlaceIds().contains(place.id()))
                .min(nearest)
                .orElseGet(() -> remaining.stream().limit(12).min(nearest).orElseThrow());
    }

    private static Item lunch(PlanRequest request, LocalDateTime time) {
        double perPerson = switch (request.comfort()) {
            case BUDGET -> 150;
            case STANDARD -> 300;
            case PREMIUM -> 700;
        };
        return new Item(ItemType.MEAL, Category.FOOD, "Lunch nearby", "Cost is an estimate", time,
                time.plusMinutes(MEAL_MINUTES), null, perPerson(perPerson, request), CostSource.ESTIMATE, null);
    }

    private static BigDecimal perPerson(double amount, PlanRequest request) {
        return BigDecimal.valueOf(amount * request.travelers()).setScale(2, RoundingMode.HALF_UP);
    }

    private static List<Day> days(PlanRequest request, Ingredients found, List<Item> items) {
        List<Day> days = new ArrayList<>();
        int number = 1;
        for (LocalDate date = request.startDate(); !date.isAfter(request.endDate()); date = date.plusDays(1)) {
            LocalDate today = date;
            List<Item> todays = items.stream()
                    .filter(item -> item.start().toLocalDate().equals(today)).toList();
            days.add(new Day(number++, date, title(todays, found), found.weather().get(date), todays));
        }
        return days;
    }

    private static String title(List<Item> items, Ingredients found) {
        List<String> visits = items.stream().filter(item -> item.type() == ItemType.VISIT)
                .map(Item::title).limit(2).toList();
        if (!visits.isEmpty()) {
            return String.join(" and ", visits);
        }
        boolean travelling = items.isEmpty() || items.stream().anyMatch(item ->
                item.type() == ItemType.TRAVEL || item.type() == ItemType.CAB);
        return travelling ? "Travel day" : "Free time in " + found.destination().name();
    }

    private static LocalDateTime later(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDateTime earlier(LocalDateTime a, LocalDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
