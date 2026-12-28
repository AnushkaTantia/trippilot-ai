package com.trippilot.places;

import java.util.regex.Pattern;

/** How hard it is to see a sight. The map knows some; well-known ones are our own judgement. */
public enum Walk {
    /** Possible with a wheelchair, at least for the most part. */
    STEP_FREE("Mostly step-free, as far as we know"),
    STEPS("There are many steps or a long walk"),
    HARD("The way up is long and steep");

    private static final Pattern USUALLY_STEPS = Pattern.compile("(?i).*\\b(water ?falls?|falls|caves?|trek|peak)\\b.*");

    private final String words;

    Walk(String words) {
        this.words = words;
    }

    public String words() {
        return words;
    }

    /** Null if nothing is known, not even from the name. */
    public static Walk to(Place place) {
        if (place.visit() != null && place.visit().walk() != null) {
            return place.visit().walk();
        }
        return USUALLY_STEPS.matcher(place.name()).matches() ? STEPS : null;
    }
}
