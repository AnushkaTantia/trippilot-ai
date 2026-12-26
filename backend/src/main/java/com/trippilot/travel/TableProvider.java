package com.trippilot.travel;

import java.time.LocalDateTime;
import java.util.List;

import com.trippilot.places.Place;

@FunctionalInterface
public interface TableProvider {
    List<Offer> search(List<Place> restaurants, LocalDateTime time, int partySize);
}
