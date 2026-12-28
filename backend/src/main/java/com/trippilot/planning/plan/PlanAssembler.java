package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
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
import com.trippilot.places.Seasons;
import com.trippilot.places.Walk;
import com.trippilot.places.WeatherService;
import com.trippilot.places.WeatherService.Climate;
import com.trippilot.places.WeatherService.DailyWeather;
import com.trippilot.planning.plan.JourneyPlanner.Journey;
import com.trippilot.planning.plan.JourneyPlanner.RoundTrip;
import com.trippilot.planning.plan.Needs.Walking;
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

/**
 * Builds a door-to-door plan from real options. This is ordinary code, not AI: it guarantees that
 * timings fit, costs add up, and nothing is invented. The AI decides what to ask it for.
 */
@Service
public class PlanAssembler {

    private static final int MAX_DAYS = 14;
    private static final int LEAVE_STATION_MINUTES = 30;
    private static final int FAR_KM = 25;
    private static final DateTimeFormatter ARRIVAL =
            DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private static final double END_OF_THE_ROAD_KM = 5;
    /** People wonder why one of these is missing. */
    private static final int FAMOUS_SIGHTS = 8;

    /** Results that stay the same whichever comfort level is chosen. */
    private record Ingredients(Place home, Place destination, List<Place> hotels,
            List<Place> restaurants, List<Place> sights, Map<LocalDate, DailyWeather> weather,
            Climate climate, List<String> notes, List<Place> withSteps) { }

    private final PlaceProvider places;
    private final RouteService routes;
    private final WeatherService weather;
    private final JourneyPlanner journeys;
    private final HotelProvider hotels;
    private final CabProvider cabs;
    private final SightseeingPlanner sightseeing;
    private final Seasons seasons;
    private final Clock clock;

    PlanAssembler(PlaceProvider places, RouteService routes, WeatherService weather,
            JourneyPlanner journeys, HotelProvider hotels, CabProvider cabs,
            SightseeingPlanner sightseeing, Seasons seasons, Clock clock) {
        this.places = places;
        this.routes = routes;
        this.weather = weather;
        this.journeys = journeys;
        this.hotels = hotels;
        this.cabs = cabs;
        this.sightseeing = sightseeing;
        this.seasons = seasons;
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
                alternatives, warnings, chosen.climate());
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
        if (request.party().adults() < 1) {
            throw new IllegalArgumentException("At least one adult has to travel with the children");
        }
        if (request.needs().seniors() > request.party().adults()) {
            throw new IllegalArgumentException("There are more people over 60 than travellers. Check the numbers.");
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
        seasons.whyClosed(destination.point(), request.startDate(), request.endDate()).ifPresent(reason -> {
            throw new IllegalArgumentException(reason);
        });
        progress.accept(PlanStep.HOTELS);
        List<Place> hotelPlaces = places.findNearby(destination.point(), PlaceKind.HOTEL, 20);
        if (hotelPlaces.isEmpty()) {
            throw new IllegalArgumentException("No hotels were found near " + destination.name());
        }
        progress.accept(PlanStep.SIGHTS);
        List<Place> allSights = sights(request, destination);
        List<Place> sights = withoutSteps(request, allSights);
        List<Place> withSteps = request.needs().walking() == Walking.NORMAL ? List.of()
                : allSights.stream().limit(FAMOUS_SIGHTS).filter(PlanAssembler::hasSteps).toList();
        List<String> notes = new ArrayList<>();
        understood(request.origin(), home).ifPresent(notes::add);
        understood(request.destination(), destination).ifPresent(notes::add);
        if (allSights.isEmpty()) {
            notes.add("We do not know the sights near %s yet, so your days there are free."
                    .formatted(destination.name()));
        }
        Climate climate = weather.climate(destination.point(), request.startDate(), request.endDate()).orElse(null);
        notes.addAll(seasons.tips(destination.point(), request.startDate(), request.endDate()));
        if (climate != null) {
            notes.addAll(climate.tips());
        }
        return new Ingredients(home, destination, hotelPlaces,
                Restaurants.suitable(places.findNearby(destination.point(), PlaceKind.RESTAURANT,
                        request.needs().food().isEmpty() ? 20 : 80), request.needs()), sights,
                weather.forecast(destination.point(), request.startDate(), request.endDate()), climate, notes,
                withSteps);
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
        boolean isEndOfTheRoad = seasons.isEndOfTheRoad(destination.point());
        List<List<Place>> byKind = kinds.stream()
                .map(kind -> places.findNearby(destination.point(), kind, 40).stream()
                        .filter(place -> !isEndOfTheRoad
                                || place.point().distanceTo(destination.point()) <= END_OF_THE_ROAD_KM).toList())
                .toList();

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

    private static String count(double number, String word) {
        return "%.0f %s%s".formatted(number, word, number == 1 ? "" : "s");
    }

    private static boolean hasSteps(Place place) {
        return Walk.to(place) == Walk.STEPS || Walk.to(place) == Walk.HARD;
    }

    /** Sights with a long climb are nothing for people who cannot walk far, unless they ask for them. */
    private static List<Place> withoutSteps(PlanRequest request, List<Place> sights) {
        Walking walking = request.needs().walking();
        if (walking == Walking.NORMAL) {
            return sights;
        }
        return sights.stream()
                .filter(place -> request.includePlaceIds().contains(place.id()) || Walk.to(place) != Walk.HARD
                        && (walking == Walking.LITTLE || Walk.to(place) != Walk.STEPS))
                // With little walking, steps are possible but not the first choice.
                .sorted(Comparator.comparing(place -> !request.includePlaceIds().contains(place.id())
                        && Walk.to(place) == Walk.STEPS)).toList();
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
        Offer room = chooseHotel(hotels.search(found.hotels(), checkIn, checkOut, request.party()),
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
                count(room.number("nights"), "night") + ", " + count(room.number("rooms"), "room"),
                atHotel, atHotel.plusMinutes(30), hotel, room.price(), CostSource.PROVIDER, room));
        if (atHotel.getHour() < 12 && checkIn.equals(atHotel.toLocalDate())) {
            warnings.add("You arrive before noon. Ask the hotel for early check-in.");
        }

        LocalDateTime leaveHotel = travelBack(request, found, back, hotel, items);
        SightseeingPlanner.Result days = sightseeing.plan(request, found.sights(), found.restaurants(), hotel,
                atHotel.plusMinutes(60), leaveHotel.minusMinutes(45));
        items.addAll(days.items());
        warnings.addAll(days.warnings());
        List<String> leftOut = found.withSteps().stream()
                .filter(place -> items.stream().noneMatch(item -> place.equals(item.place())))
                .map(Place::name).limit(3).toList();
        if (!leftOut.isEmpty()) {
            warnings.add("Not in this plan because of the steps or the long walk: %s."
                    .formatted(String.join(", ", leftOut)));
        }
        warnings.addAll(FamilyTips.of(request, EnumSet.of(out.offer().type(), back.offer().type())));

        items.sort(Comparator.comparing(Item::start));
        Map<Category, BigDecimal> costs = new EnumMap<>(Category.class);
        items.forEach(item -> costs.merge(item.category(), item.cost(), BigDecimal::add));
        BigDecimal total = costs.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        return new TripPlan(
                "%s to %s, %d days".formatted(found.home().name(), found.destination().name(),
                        ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1),
                request, found.home(), found.destination(), request.comfort(),
                days(request, found, items), costs, total, "INR", List.of(), warnings,
                found.climate());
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
}
