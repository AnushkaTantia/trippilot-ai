package com.trippilot.travel;

import java.time.LocalDate;
import java.util.List;

import com.trippilot.places.Place;

@FunctionalInterface
public interface HotelProvider {
    List<Offer> search(List<Place> hotels, LocalDate checkIn, LocalDate checkOut, int travelers);
}
