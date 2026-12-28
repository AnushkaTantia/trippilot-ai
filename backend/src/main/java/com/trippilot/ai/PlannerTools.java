package com.trippilot.ai;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import com.trippilot.places.Place;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.PlaceProvider;
import com.trippilot.places.VisitInfo;
import com.trippilot.places.WeatherService;
import com.trippilot.places.WeatherService.DailyWeather;
import com.trippilot.planning.plan.PlanAssembler;
import com.trippilot.planning.plan.PlanRequest;
import com.trippilot.planning.plan.TripPlan;
import com.trippilot.planning.plan.TripPlan.Alternative;
import com.trippilot.planning.plan.TripPlan.Category;
import com.trippilot.planning.plan.TripPlan.Item;
import com.trippilot.planning.plan.TripPlan.ItemType;
import com.trippilot.user.dto.PreferencesDto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

/**
 * Everything the model is allowed to do for one user in one conversation. All tools only read or
 * propose: none of them can save a trip, book or pay.
 */
class PlannerTools {

    record Option(String destination, BigDecimal total, String comfort, String travel, String problem) { }

    record NamedPlace(String id, String name, String address, VisitInfo visit) { }

    record DaySummary(int day, LocalDate date, String title, List<String> items) { }

    record PlanSummary(String title, String comfort, BigDecimal total, Map<Category, BigDecimal> costs,
            List<DaySummary> days, List<Alternative> alternatives, List<String> warnings) { }

    private static final int MAX_COMPARED = 3;

    private final PlaceProvider places;
    private final WeatherService weather;
    private final PlanAssembler assembler;
    private final Validator validator;
    private final TravelGuides guides;
    private final PreferencesDto preferences;
    private final Consumer<TripPlan> onPlan;

    PlannerTools(PlaceProvider places, WeatherService weather, PlanAssembler assembler,
            Validator validator, TravelGuides guides, PreferencesDto preferences, Consumer<TripPlan> onPlan) {
        this.places = places;
        this.weather = weather;
        this.assembler = assembler;
        this.validator = validator;
        this.guides = guides;
        this.preferences = preferences;
        this.onPlan = onPlan;
    }

    @Tool(name = "get_my_preferences", description = "The traveller's saved travel preferences")
    PreferencesDto preferences() {
        return preferences;
    }

    @Tool(name = "search_places", description = """
            Real places to visit near an Indian destination, the best known first, with entry fee and opening \
            hours where known. Use the returned ids in build_plan to include or exclude a place.""")
    List<NamedPlace> searchPlaces(
            @ToolParam(description = "City or town, for example Kochi") String destination,
            @ToolParam(description = "What kind of place") PlaceKind interest) {
        Place center = locate(destination);
        return places.findNearby(center.point(), interest, 15).stream()
                .map(place -> new NamedPlace(place.id(), place.name(), place.address(), place.visit())).toList();
    }

    @Tool(name = "get_weather", description = """
            Daily forecast for a destination. Only covers about the next 15 days; empty beyond that.""")
    Collection<DailyWeather> weather(String destination, LocalDate from, LocalDate to) {
        return weather.forecast(locate(destination).point(), from, to).values();
    }

    @Tool(name = "search_travel_guides", description = """
            Advice from TripPilot's own travel guides: best season, local customs, food, what to pack, \
            trains and safety. Mention the guide's name when you use it. Not for prices or opening times.""")
    List<TravelGuides.Passage> searchGuides(@ToolParam(description = "What you want to know") String question) {
        return guides.search(question);
    }

    @Tool(name = "compare_destinations", description = """
            Prices the same trip to up to 3 destinations, so you can recommend one that fits the \
            budget. Pass complete trip details; the destination field is ignored.""")
    List<Option> compare(List<String> destinations, PlanRequest trip) {
        List<Option> options = new ArrayList<>();
        for (String destination : destinations.stream().distinct().limit(MAX_COMPARED).toList()) {
            try {
                TripPlan plan = assembler.assemble(check(forDestination(trip, destination)));
                String travel = plan.days().stream().flatMap(day -> day.items().stream())
                        .filter(item -> item.type() == ItemType.TRAVEL).map(Item::title)
                        .collect(Collectors.joining(", "));
                options.add(new Option(destination, plan.total(), plan.comfort().name(), travel, null));
            } catch (IllegalArgumentException e) {
                options.add(new Option(destination, null, null, null, e.getMessage()));
            }
        }
        return options;
    }

    @Tool(name = "build_plan", description = """
            Builds the complete door-to-door plan with real options and prices and shows it to the \
            user. Call it again with changed details whenever the user wants something different.""")
    PlanSummary buildPlan(PlanRequest trip) {
        TripPlan plan = assembler.assemble(check(trip));
        onPlan.accept(plan);
        return summarise(plan);
    }

    static PlanSummary summarise(TripPlan plan) {
        List<DaySummary> days = plan.days().stream().map(day -> new DaySummary(day.number(), day.date(),
                day.title(), day.items().stream().map(PlannerTools::line).toList()))
                .toList();
        return new PlanSummary(plan.title(), plan.comfort().name(), plan.total(), plan.costs(), days,
                plan.alternatives(), plan.warnings());
    }

    private static String line(Item item) {
        String line = "%s %s (₹%s)".formatted(item.start().toLocalTime(), item.title(), item.cost().toPlainString());
        return item.type() == ItemType.VISIT ? line + ". " + item.note() : line;
    }

    private Place locate(String text) {
        return places.findLocations(text).stream().findFirst().orElseThrow(() ->
                new IllegalArgumentException("Could not find \"" + text + "\" in India"));
    }

    private PlanRequest check(PlanRequest request) {
        Set<ConstraintViolation<PlanRequest>> problems = validator.validate(request);
        if (!problems.isEmpty()) {
            throw new IllegalArgumentException(problems.stream()
                    .map(problem -> problem.getPropertyPath() + " " + problem.getMessage())
                    .sorted().collect(Collectors.joining("; ")));
        }
        return request;
    }

    private static PlanRequest forDestination(PlanRequest trip, String destination) {
        return new PlanRequest(trip.origin(), destination, trip.startDate(), trip.endDate(),
                trip.travelers(), trip.budget(), trip.transport(), trip.comfort(), trip.pace(),
                trip.interests(), List.of(), List.of());
    }
}
