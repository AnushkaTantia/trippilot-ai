package com.trippilot.travel;

import java.time.LocalDate;
import java.util.List;

import com.trippilot.places.Point;

/** Long-distance travel between the stations or airports nearest to two points. */
@FunctionalInterface
public interface TransportProvider {
    List<Offer> search(Point from, Point to, LocalDate date, int travelers);
}
