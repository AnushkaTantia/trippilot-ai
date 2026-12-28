package com.trippilot.planning.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.trippilot.places.OpeningHours;
import com.trippilot.places.Place;
import com.trippilot.places.PlaceKind;
import com.trippilot.places.VisitInfo;
import com.trippilot.places.Walk;
import com.trippilot.planning.plan.TripPlaces.SightOption;

/** Describes sights for people who look for something to add. */
final class SightOptions {

    private SightOptions() { }

    /** @param dates the days of the trip */
    static SightOption of(Place place, List<PlaceKind> kinds, Place destination, List<LocalDate> dates) {
        Optional<OpeningHours> hours = SightseeingPlanner.openingHours(place);
        List<LocalDate> closedOn = hours.map(open -> dates.stream().filter(date -> !open.isOpen(date)).toList())
                .orElse(List.of());
        LocalDate date = dates.stream().filter(day -> !closedOn.contains(day)).findFirst().orElse(dates.getFirst());
        VisitInfo info = place.visit() == null ? null : place.visit().on(date);
        Walk walk = Walk.to(place);
        return new SightOption(place.id(), place.name(), kinds, kilometres(place, destination),
                (info == null ? "Entry fee is an estimate." : info.describe(date, false))
                        + (walk == null ? "" : " " + walk.words() + "."), closedOn);
    }

    static double kilometres(Place place, Place destination) {
        return Math.round(place.point().distanceTo(destination.point()) * 10) / 10.0;
    }
}
