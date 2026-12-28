package com.trippilot.planning.plan;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** One day as somebody arranged it by hand: what they do, in this order. */
public record DayPlan(@NotNull LocalDate date, @Size(max = 15) List<@NotNull @Valid Stop> stops) {

    /** EVENT is something of their own, such as a wedding or a visit to friends. */
    public enum Kind { VISIT, LUNCH, DINNER, EVENT }

    /**
     * @param placeId the sight or the restaurant. Lunch and events have none
     * @param title   the name, also for messages when the place is gone
     * @param start   null: as soon as they can be there
     * @param minutes null: as long as people usually stay
     */
    public record Stop(@NotNull Kind kind, @Size(max = 120) String placeId, @NotBlank @Size(max = 100) String title,
            LocalTime start, @Min(15) @Max(720) Integer minutes) { }

    public DayPlan {
        stops = stops == null ? List.of() : List.copyOf(stops);
    }
}
