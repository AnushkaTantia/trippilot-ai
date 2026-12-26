package com.trippilot.travel;

import java.time.LocalDateTime;
import java.util.List;

@FunctionalInterface
public interface CabProvider {
    List<Offer> search(double distanceKm, int passengers, LocalDateTime pickup);
}
