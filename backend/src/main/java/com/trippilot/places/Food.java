package com.trippilot.places;

import java.util.regex.Pattern;

/** What people can or want to eat. */
public enum Food {
    VEGETARIAN("vegetarian food"),
    JAIN("Jain food, without onion and garlic"),
    VEGAN("vegan food"),
    HALAL("halal food");

    private static final Pattern VEGETARIAN_NAME = Pattern.compile(
            "(?i).*(\\b(veg|veggie|vegis|vegetarian|udupi|vaishno|vaishnav|s[au]ttvi[ck]|satvi[ck]|jain)\\b|bhoj[ea]?nal).*");
    private static final Pattern MEAT_NAME = Pattern.compile(
            "(?i).*(non.?veg|chicken|mutton|biri?yani|ke?a?bab|\\bfish|sea ?food|prawn|crab|beef|steak|\\bmeat|shawarma"
                    + "|barbe[cq]ue|\\bbbq\\b|\\bkfc\\b|\\bbar\\b).*");
    private static final Pattern PORK_OR_ALCOHOL_NAME = Pattern.compile("(?i).*(\\bpork\\b|\\bbar\\b|\\bpub\\b|\\bwine|\\bbeer).*");

    private final String words;

    Food(String words) {
        this.words = words;
    }

    public String words() {
        return words;
    }

    /** "Udupi Krishna" and "Brahmin's Pure Veg" are vegetarian restaurants. */
    public boolean isInName(String restaurant) {
        return switch (this) {
            case VEGETARIAN, JAIN -> VEGETARIAN_NAME.matcher(restaurant).matches()
                    && !MEAT_NAME.matcher(restaurant).matches();
            case VEGAN -> restaurant.toLowerCase().contains("vegan");
            case HALAL -> restaurant.toLowerCase().contains("halal");
        };
    }

    /** Nobody wants to be sent to "Chicken Corner" after asking for vegetarian food. */
    public boolean clashesWith(String restaurant) {
        return (this == HALAL ? PORK_OR_ALCOHOL_NAME : MEAT_NAME).matcher(restaurant).matches();
    }
}
