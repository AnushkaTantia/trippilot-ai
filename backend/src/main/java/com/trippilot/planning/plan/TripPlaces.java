package com.trippilot.planning.plan;

import java.time.LocalDate;
import java.util.List;

import com.trippilot.places.PlaceKind;

/** What people can add to their days. The best known sights and the nearest restaurants come first. */
public record TripPlaces(List<SightOption> sights, List<RestaurantOption> restaurants) {

    /**
     * @param kilometres from the middle of the town
     * @param note       the entry fee, the opening hours and how hard it is to walk there
     * @param closedOn   the days of the trip on which it is closed
     */
    public record SightOption(String id, String name, List<PlaceKind> kinds, double kilometres, String note,
            List<LocalDate> closedOn) { }

    public record RestaurantOption(String id, String name, double kilometres, String note) { }
}
