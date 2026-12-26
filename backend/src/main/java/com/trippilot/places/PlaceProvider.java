package com.trippilot.places;

import java.util.List;

/** Finds real-world places. */
public interface PlaceProvider {

    /** Towns, cities and regions that match the text, best match first. */
    List<Place> findLocations(String text);

    /** Towns to offer while somebody is still typing. */
    default List<Place> suggest(String text) {
        return findLocations(text);
    }

    List<Place> findNearby(Point center, PlaceKind kind, int limit);
}
