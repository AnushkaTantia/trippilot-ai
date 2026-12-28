package com.trippilot.planning.plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import com.trippilot.places.Food;
import com.trippilot.places.Place;

/** Finds restaurants for people who do not eat everything, and tells them what to ask for. */
final class Restaurants {

    private Restaurants() { }

    /** The ones that surely have the right food first, otherwise in the same order. */
    static List<Place> suitable(List<Place> restaurants, Needs needs) {
        if (needs.food().isEmpty()) {
            return restaurants;
        }
        List<Place> suitable = restaurants.stream()
                .filter(place -> needs.food().stream().noneMatch(food -> food.clashesWith(place.name())
                        && !isKnownFor(place, food)))
                .sorted(Comparator.comparing(place -> !isKnownFor(place, needs))).toList();
        return suitable.isEmpty() ? restaurants : suitable;
    }

    private static boolean isKnownFor(Place place, Needs needs) {
        return needs.food().stream().allMatch(food -> isKnownFor(place, food));
    }

    private static boolean isKnownFor(Place place, Food food) {
        List<Food> serves = place.serves() == null ? List.of() : place.serves();
        // Hardly any map says "Jain", but a vegetarian kitchen knows what it means.
        return serves.contains(food) || food == Food.JAIN && serves.contains(Food.VEGETARIAN)
                || food.isInName(place.name());
    }

    /** Null if everybody eats everything. The place is null if people choose one themselves. */
    static String note(Place place, Needs needs) {
        List<String> parts = new ArrayList<>();
        String words = needs.food().stream()
                .filter(food -> food != Food.VEGETARIAN || !needs.food().contains(Food.JAIN))
                .map(Food::words).collect(Collectors.joining(" and "));
        if (place != null && !words.isEmpty() && isKnownFor(place, needs) && !needs.food().contains(Food.JAIN)) {
            parts.add("Has " + words + (place.serves() == null ? ", by its name" : ", according to the map"));
        } else if (!words.isEmpty()) {
            parts.add("Ask for " + words);
        }
        if (needs.foodNote() != null) {
            parts.add("Tell them: " + needs.foodNote());
        }
        return parts.isEmpty() ? null : String.join(". ", parts);
    }
}
