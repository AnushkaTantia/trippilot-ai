package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
import com.trippilot.planning.plan.Choices.Skip;
import com.trippilot.planning.plan.JourneyPlanner.Journey;
import com.trippilot.planning.plan.JourneyPlanner.Journeys;
import com.trippilot.planning.plan.JourneyPlanner.RoundTrip;
import com.trippilot.planning.plan.Needs.Walking;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.planning.plan.PlanRequest.Transport;
import com.trippilot.planning.plan.TripPlaces.RestaurantOption;
import com.trippilot.planning.plan.TripPlan.Alternative;
import com.trippilot.planning.plan.TripPlan.Category;
import com.trippilot.planning.plan.TripPlan.CostSource;
import com.trippilot.planning.plan.TripPlan.Day;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;
import com.trippilot.travel.CabProvider;
import com.trippilot.travel.HotelProvider;
import com.trippilot.travel.Offer;
import com.trippilot.travel.Taxes;
import com.trippilot.travel.TrainRide;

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
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    private static final String NOT_IN_COSTS = "You take care of this yourself. It is not in the costs.";
    private static final double END_OF_THE_ROAD_KM = 5;
    /** People wonder why one of these is missing. */
    private static final int FAMOUS_SIGHTS = 8;

    /** Results that stay the same whichever comfort level is chosen. */
    private record Ingredients(Place home, Place destination, List<Place> hotels,
            List<Place> restaurants, List<Place> sights, Map<LocalDate, DailyWeather> weather,
            Climate climate, List<String> notes, List<Place> withSteps, Journeys journeys) { }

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
        for (Comfort comfort : Comfort.values()) {
            plans.put(comfort, build(request.withComfort(comfort), ingredients));
            if (plans.size() == 1) {
                // The first one takes the longest. The others compare the prices of the same journeys.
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
                chosen.comfort(), chosen.days(), chosen.costs(), chosen.total(), chosen.range(),
                chosen.taxes(), chosen.currency(),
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
        validateOwnTimes(request);
    }

    private static void validateOwnTimes(PlanRequest request) {
        LocalDateTime arrival = request.choices().hasOwnWayThere()
                ? request.choices().arrival(request) : request.startDate().atStartOfDay();
        LocalDateTime departure = request.choices().hasOwnWayBack()
                ? request.choices().departure(request) : request.endDate().atTime(23, 59);
        if (arrival.toLocalDate().isBefore(request.startDate())
                || departure.toLocalDate().isAfter(request.endDate())) {
            throw new IllegalArgumentException("You can only arrive and leave between %s and %s."
                    .formatted(DAY.format(request.startDate()), DAY.format(request.endDate())));
        }
        if (!departure.toLocalDate().isAfter(arrival.toLocalDate())) {
            throw new IllegalArgumentException("You have to stay at least one night. Check when you arrive and leave.");
        }
    }

    /** Plans the same trip again with what somebody chose or changed by hand. */
    public TripPlan choose(TripPlan plan, Choices choices) {
        TripPlan changed = assemble(plan.request().withChoices(choices));
        List<DayPlan> before = plan.request().choices().days();
        // When a train changes, a day can become too short. But people should not save a day that does not work.
        choices.days().stream().filter(day -> !before.contains(day))
                .flatMap(day -> OwnDays.problemOn(day.date(), changed).stream()).findFirst().ifPresent(problem -> {
                    throw new IllegalArgumentException(problem);
                });
        return changed;
    }

    /** What the travellers of this plan can add to their days. */
    public TripPlaces places(TripPlan plan) {
        PlanRequest request = plan.request();
        Place destination = plan.destination();
        Map<PlaceKind, List<Place>> byKind = new EnumMap<>(PlaceKind.class);
        Arrays.stream(PlaceKind.values()).filter(PlanAssembler::isSight)
                .forEach(kind -> byKind.put(kind, sights(kind, destination)));
        List<Place> unique = new ArrayList<>();
        byKind.values().stream().flatMap(List::stream).forEach(place -> addOnce(place, unique));
        List<LocalDate> dates = request.startDate().datesUntil(request.endDate().plusDays(1)).toList();
        return new TripPlaces(
                unique.stream().map(place -> SightOptions.of(place, byKind.entrySet().stream()
                        .filter(entry -> entry.getValue().contains(place)).map(Map.Entry::getKey).toList(),
                        destination, dates)).toList(),
                restaurants(request, destination).stream().map(place -> new RestaurantOption(place.id(), place.name(),
                        SightOptions.kilometres(place, destination), Restaurants.note(place, request.needs()))).toList());
    }

    /** Everything the travellers of this plan can choose instead. */
    public TripOptions options(TripPlan plan) {
        PlanRequest request = plan.request().withComfort(plan.comfort());
        validate(request);
        return new OptionLists(request, plan, hotels, journeys, places).create();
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
        boolean isByHand = request.choices().hasOwnDays();
        List<Place> allSights = isByHand ? everySight(destination) : sights(request, destination);
        List<Place> sights = isByHand ? allSights : withoutSteps(request, allSights);
        List<Place> withSteps = isByHand || request.needs().walking() == Walking.NORMAL ? List.of()
                : allSights.stream().limit(FAMOUS_SIGHTS).filter(PlanAssembler::hasSteps).toList();
        List<String> notes = new ArrayList<>();
        understood(request.origin(), home).ifPresent(notes::add);
        understood(request.destination(), destination).ifPresent(notes::add);
        if (allSights.isEmpty() && !isByHand) {
            notes.add("We do not know the sights near %s yet, so your days there are free."
                    .formatted(destination.name()));
        }
        progress.accept(PlanStep.TRAVEL);
        Journeys found = journeys.search(request, home.point(), destination.point());
        Climate climate = weather.climate(destination.point(), request.startDate(), request.endDate()).orElse(null);
        notes.addAll(seasons.tips(destination.point(), request.startDate(), request.endDate()));
        if (climate != null) {
            notes.addAll(climate.tips());
        }
        return new Ingredients(home, destination, hotelPlaces,
                restaurants(request, destination), sights,
                weather.forecast(destination.point(), request.startDate(), request.endDate()), climate, notes,
                withSteps, found);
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
                .filter(PlanAssembler::isSight).toList());
        if (!kinds.contains(PlaceKind.SIGHTS)) {
            kinds.add(PlaceKind.SIGHTS);
        }
        List<List<Place>> byKind = kinds.stream().map(kind -> sights(kind, destination)).toList();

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

    private List<Place> sights(PlaceKind kind, Place destination) {
        boolean isEndOfTheRoad = seasons.isEndOfTheRoad(destination.point());
        return places.findNearby(destination.point(), kind, 40).stream().filter(place -> !isEndOfTheRoad
                || place.point().distanceTo(destination.point()) <= END_OF_THE_ROAD_KM).toList();
    }

    /** People who arrange their days themselves can choose any sight, also twice under two names. */
    private List<Place> everySight(Place destination) {
        return Arrays.stream(PlaceKind.values()).filter(PlanAssembler::isSight)
                .flatMap(kind -> sights(kind, destination).stream()).toList();
    }

    private static boolean isSight(PlaceKind kind) {
        return kind != PlaceKind.HOTEL && kind != PlaceKind.RESTAURANT;
    }

    private List<Place> restaurants(PlanRequest request, Place destination) {
        return Restaurants.suitable(places.findNearby(destination.point(), PlaceKind.RESTAURANT,
                request.needs().food().isEmpty() ? 20 : 80), request.needs());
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
        Choices choices = request.choices();
        RoundTrip trip = journeys.plan(request, found.journeys(), home, destination).orElseGet(() -> {
            RoundTrip other = journeys.plan(request.withTransport(Transport.ANY), found.journeys(), home, destination)
                    .orElseThrow(() -> new IllegalArgumentException(
                            seasons.whyNoRoad(home, destination, request.startDate())
                                    .orElse("This journey needs more time. Add a day or two to your trip.")));
            warnings.add("Going by %s does not fit this trip, so we chose another way to travel."
                    .formatted(request.transport() == Transport.ROAD ? "car"
                            : request.transport().name().toLowerCase(Locale.ROOT)));
            return other;
        });
        List<Item> items = new ArrayList<>();

        Journey out = trip.outbound();
        Journey back = trip.inbound();
        LocalDate checkIn = checkIn(request, trip);
        Offer room = choices.hasOwnPlace() ? null : chooseHotel(hotels.search(found.hotels(), checkIn,
                back.departure().toLocalDate(), request.party()), request.comfort(), choices.hotel());
        Place hotel = room == null ? found.destination() : found.hotels().stream()
                .filter(place -> place.id().equals(room.text("placeId"))).findFirst().orElseThrow();
        if (isIgnored(choices.outbound(), out.key()) || isIgnored(choices.inbound(), back.key())
                || room != null && isIgnored(choices.hotel(), hotel.id())) {
            warnings.add("Something you chose is no longer possible, so we chose something else for it.");
        }

        LocalDateTime atHotel = travelThere(request, found, out, hotel, items);
        if (!out.byRoad() && !out.isOwn()) {
            farFromHub(found.home(), out.from(), hubName(out, "fromCity")).ifPresent(warnings::add);
            farFromHub(found.destination(), out.to(), hubName(out, "toCity")).ifPresent(warnings::add);
        }
        double toHotel = found.destination().point().distanceTo(hotel.point());
        if (room != null && toHotel > FAR_KM) {
            warnings.add("Your hotel is about %.0f km from %s, the nearest we found."
                    .formatted(toHotel, found.destination().name()));
        }
        items.add(room == null
                // Without a place: nobody knows the address, and a pin in the middle of the town would be wrong.
                ? new Item(ItemType.STAY, Category.STAY, "Arrive where you stay", NOT_IN_COSTS, atHotel,
                        atHotel.plusMinutes(30), null, BigDecimal.ZERO, CostSource.NONE, null)
                : new Item(ItemType.STAY, Category.STAY, "Check in at " + hotel.name(),
                        count(room.number("nights"), "night") + ", " + count(room.number("rooms"), "room")
                                + usually(room),
                        atHotel, atHotel.plusMinutes(30), hotel, room.price(), CostSource.PROVIDER, room));
        if (room != null && atHotel.getHour() < 12 && checkIn.equals(atHotel.toLocalDate())) {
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
        if (Stream.of(out, back).anyMatch(journey -> !journey.isOwn() && !journey.offer().trains().isEmpty())) {
            warnings.add("The train times come from an older timetable, and some trains do not run every day. "
                    + "Check your train on your day before you book.");
        }
        warnings.addAll(FamilyTips.of(request, Stream.of(out.offer(), back.offer(), room)
                .filter(Objects::nonNull).map(Offer::type).collect(Collectors.toSet())));
        ownParts(choices).ifPresent(warnings::add);

        items.sort(Comparator.comparing(Item::start));
        Map<Category, BigDecimal> costs = new EnumMap<>(Category.class);
        items.forEach(item -> costs.merge(item.category(), item.cost(), BigDecimal::add));
        BigDecimal total = costs.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        return new TripPlan(
                "%s to %s, %d days".formatted(found.home().name(), found.destination().name(),
                        ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1),
                request, found.home(), found.destination(), request.comfort(),
                days(request, found, items), costs, total, PriceRanges.of(items, total),
                items.stream().map(PlanAssembler::taxes).reduce(BigDecimal.ZERO, BigDecimal::add), "INR", List.of(),
                warnings, found.climate());
    }

    private static BigDecimal taxes(Item item) {
        return item.offer() == null ? Taxes.inside(item.type().offerType(), Map.of(), item.cost())
                : Taxes.inside(item.offer().type(), item.offer().details(), item.cost());
    }

    private static Optional<String> farFromHub(Place place, Point hub, String name) {
        double kilometres = RouteService.estimate(place.point(), hub).distanceKm();
        return kilometres < FAR_KM ? Optional.empty() : Optional.of(
                "We chose %s for %s, about %.0f km away. The cab is included."
                        .formatted(name, place.name(), kilometres));
    }

    /** Arriving before 6 am needs the room from the night before. */
    static LocalDate checkIn(PlanRequest request, RoundTrip trip) {
        LocalDateTime arrival = trip.outbound().arrival();
        return arrival.getHour() < 6 && arrival.toLocalDate().isAfter(request.startDate())
                ? arrival.toLocalDate().minusDays(1) : arrival.toLocalDate();
    }

    private static boolean isIgnored(String choice, String used) {
        return choice != null && !choice.equals(used);
    }

    private static Optional<String> ownParts(Choices choices) {
        List<String> parts = new ArrayList<>();
        if (choices.hasOwnWayThere()) {
            parts.add("the way there");
        }
        if (choices.hasOwnWayBack()) {
            parts.add("the way back");
        }
        if (choices.hasOwnPlace()) {
            parts.add("the hotel");
        }
        if (choices.skips(Skip.CABS)) {
            parts.add("cabs");
        }
        if (choices.skips(Skip.FOOD)) {
            parts.add("food");
        }
        return parts.isEmpty() ? Optional.empty() : Optional.of(
                "You take care of this yourself, so it is not in the costs: " + String.join(", ", parts) + ".");
    }

    private static Offer chooseHotel(List<Offer> rooms, Comfort comfort, String choice) {
        Optional<Offer> chosen = rooms.stream().filter(room -> room.text("placeId").equals(choice)).findFirst();
        if (chosen.isPresent()) {
            return chosen.get();
        }
        List<Offer> matching = rooms.stream()
                .filter(room -> comfort.name().equals(room.text("comfort"))).toList();
        // The cheapest premium room is still premium, so there is no need to take the dearest one.
        List<Offer> all = matching.isEmpty() ? rooms : matching;
        BigDecimal price = JourneyPlanner.pick(all, matching.isEmpty() || comfort == Comfort.STANDARD
                ? comfort : Comfort.BUDGET).price();
        // The list begins with the best place, and many rooms have the same price.
        return all.stream().filter(room -> room.price().equals(price)).findFirst().orElseThrow();
    }

    private LocalDateTime travelThere(PlanRequest request, Ingredients found, Journey out, Place hotel,
            List<Item> items) {
        if (out.isOwn()) {
            items.add(ownWay("Your own way to " + found.destination().name(), out.arrival()));
            return out.arrival();
        }
        if (out.byRoad()) {
            items.add(mainLeg(out, found.home().name(), found.destination().name()));
            return out.arrival();
        }
        String hub = hubName(out, "toCity");
        Route toHub = routes.drive(found.home().point(), out.from());
        LocalDateTime pickup = out.departure().minusMinutes(out.bufferMinutes() + toHub.minutes());
        LocalDateTime tripStart = request.startDate().atStartOfDay();
        items.add(cab(request, "to " + hubName(out, "fromCity"),
                pickup.isBefore(tripStart) ? tripStart : pickup, toHub, found.home(), Category.TRANSPORT));
        items.add(mainLeg(out, null, null));
        Route toHotel = routes.drive(out.to(), hotel.point());
        LocalDateTime leaveHub = out.arrival().plusMinutes(LEAVE_STATION_MINUTES);
        items.add(cab(request, "from %s to %s".formatted(hub,
                request.choices().hasOwnPlace() ? "where you stay" : "your hotel"), leaveHub, toHotel, hotel,
                Category.TRANSPORT));
        return leaveHub.plusMinutes(toHotel.minutes());
    }

    private LocalDateTime travelBack(PlanRequest request, Ingredients found, Journey back, Place hotel,
            List<Item> items) {
        if (back.isOwn()) {
            items.add(ownWay("Your own way home", back.departure()));
            return back.departure();
        }
        if (back.byRoad()) {
            items.add(mainLeg(back, found.destination().name(), found.home().name()));
            return back.departure();
        }
        Route toHub = routes.drive(hotel.point(), back.from());
        LocalDateTime pickup = back.departure().minusMinutes(back.bufferMinutes() + toHub.minutes());
        items.add(cab(request, "to " + hubName(back, "fromCity"), pickup, toHub, hotel,
                Category.TRANSPORT));
        items.add(mainLeg(back, null, null));
        items.add(cab(request, "home", back.arrival().plusMinutes(LEAVE_STATION_MINUTES),
                routes.drive(back.to(), found.home().point()), found.home(), Category.TRANSPORT));
        return pickup;
    }

    private static Item ownWay(String title, LocalDateTime time) {
        return new Item(ItemType.TRAVEL, Category.TRANSPORT, title, NOT_IN_COSTS, time, null, null, BigDecimal.ZERO,
                CostSource.NONE, null);
    }

    private static String hubName(Journey journey, String key) {
        return journey.offer().text(key) + switch (journey.offer().type()) {
            case FLIGHT -> " airport";
            case BUS -> " bus stand";
            default -> " station";
        };
    }

    private static Item mainLeg(Journey journey, String from, String to) {
        Offer offer = journey.offer();
        String title = journey.byRoad() ? "Drive from " + from + " to " + to : offer.title();
        List<String> parts = new ArrayList<>();
        if (!offer.trains().isEmpty()) {
            parts.add(TrainRide.describe(offer.trains()));
        } else if (offer.number("changes") > 0) {
            parts.add("There is usually no direct flight, so you change once");
        }
        parts.add(journey.byRoad() ? offer.title() : offer.text("travelClass"));
        parts.add("Arrives about " + ARRIVAL.format(journey.arrival()));
        String note = String.join(". ", parts) + usually(offer);
        return new Item(ItemType.TRAVEL, Category.TRANSPORT, title, note, journey.departure(),
                journey.arrival(), null, offer.price(), CostSource.PROVIDER, offer);
    }

    private static String usually(Offer offer) {
        return offer.range() == null ? "" : ". Usually " + offer.range();
    }

    private Item cab(PlanRequest request, String way, LocalDateTime pickup, Route route, Place place,
            Category category) {
        if (request.choices().skips(Skip.CABS)) {
            return new Item(ItemType.CAB, category, "Go " + way,
                    "%.0f km, about %d minutes".formatted(route.distanceKm(), route.minutes()), pickup,
                    pickup.plusMinutes(route.minutes()), place, BigDecimal.ZERO, CostSource.NONE, null);
        }
        Offer offer = JourneyPlanner.pick(
                cabs.search(route.distanceKm(), request.travelers(), pickup), request.comfort());
        String note = "%s, %.0f km%s".formatted(offer.title(), route.distanceKm(),
                route.estimated() ? " (estimated distance)" : "");
        return new Item(ItemType.CAB, category, "Cab " + way, note, pickup,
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
        List<String> visits = items.stream()
                .filter(item -> item.type() == ItemType.VISIT || item.type() == ItemType.EVENT)
                .map(Item::title).limit(2).toList();
        if (!visits.isEmpty()) {
            return String.join(" and ", visits);
        }
        boolean travelling = items.isEmpty() || items.stream().anyMatch(item ->
                item.type() == ItemType.TRAVEL || item.type() == ItemType.CAB);
        return travelling ? "Travel day" : "Free time in " + found.destination().name();
    }
}
