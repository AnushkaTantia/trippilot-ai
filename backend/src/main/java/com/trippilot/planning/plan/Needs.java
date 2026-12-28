package com.trippilot.planning.plan;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.trippilot.places.Food;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What the people who travel need. Everything is optional. */
public record Needs(
        @JsonPropertyDescription("Age of each traveller below 18. They are part of the number of travellers.")
        @Size(max = 11) List<@NotNull @Min(0) @Max(17) Integer> childAges,
        @JsonPropertyDescription("How many of the travellers are 60 or older")
        @Min(0) @Max(12) Integer seniors,
        Walking walking,
        @Size(max = 4) List<@NotNull Food> food,
        @JsonPropertyDescription("Allergies and other food wishes, for example: no nuts")
        @Size(max = 200) String foodNote) {

    /** LITTLE: no long climbs, few steps. WHEELCHAIR: no steps at all. */
    public enum Walking { NORMAL, LITTLE, WHEELCHAIR }

    static final Needs NONE = new Needs(null, null, null, null, null);
    private static final int SMALL_CHILD = 6;

    public Needs {
        childAges = childAges == null ? List.of() : List.copyOf(childAges);
        seniors = seniors == null ? 0 : seniors;
        walking = walking == null ? Walking.NORMAL : walking;
        food = food == null ? List.of() : List.copyOf(food);
        foodNote = foodNote == null || foodNote.isBlank() ? null : foodNote.strip();
    }

    boolean hasSmallChild() {
        return childAges.stream().anyMatch(age -> age < SMALL_CHILD);
    }

    /** Fewer sights, a rest after lunch, and no travel at night. */
    boolean wantsCalmDays() {
        return hasSmallChild() || seniors > 0 || walking != Walking.NORMAL;
    }
}
