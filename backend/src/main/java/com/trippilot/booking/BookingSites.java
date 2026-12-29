package com.trippilot.booking;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import com.trippilot.booking.OwnBookingService.Details;
import com.trippilot.booking.OwnBookingService.Site;
import com.trippilot.travel.OfferType;

/** The websites where a part of the trip can really be booked, filled in as far as each site allows. */
public final class BookingSites {

    /** Longer rides are booked as outstation cabs, ahead of the trip. */
    static final double OUTSTATION_KM = 100;

    private BookingSites() { }

    static List<Site> forBooking(OfferType type, Details details, String city) {
        return switch (type) {
            // IRCTC has no links to a filled-in search.
            case TRAIN -> List.of(new Site("IRCTC", "https://www.irctc.co.in/nget/train-search"));
            // Their pages for one route stay empty for many towns, as if there were no buses.
            case BUS -> List.of(new Site("redBus", "https://www.redbus.in/"),
                    new Site("AbhiBus", "https://www.abhibus.com/"));
            case FLIGHT -> List.of(new Site("Google Flights", flights(details.from(), details.to(),
                    details.departure().toLocalDate(), details.adults(), details.childAges().size())));
            case HOTEL -> List.of(
                    new Site("Booking.com", hotel(details.place(), city, details.checkIn(), details.checkOut(),
                            details.rooms(), details.adults(), details.childAges())),
                    map(details.place(), city));
            case CAB -> isOutstation(details)
                    ? List.of(new Site("Savaari", "https://www.savaari.com/"))
                    : List.of(new Site("Uber", "https://www.uber.com/in/en/"),
                            new Site("Ola", "https://www.olacabs.com/"));
            case RESTAURANT -> List.of(map(details.place(), city));
        };
    }

    /** Real prices on Google Flights. */
    public static String flights(String from, String to, LocalDate date, int adults, int children) {
        return "https://www.google.com/travel/flights?q=" + encode("One way flights from %s to %s on %s for %d adults%s"
                .formatted(from, to, date, adults, children == 0 ? "" : " and %d %s".formatted(children,
                        children == 1 ? "child" : "children")));
    }

    /** Real prices of one hotel on Booking.com. */
    public static String hotel(String name, String city, LocalDate checkIn, LocalDate checkOut, int rooms, int adults,
            List<Integer> childAges) {
        return ("https://www.booking.com/searchresults.html?ss=%s&checkin=%s&checkout=%s"
                + "&group_adults=%d&no_rooms=%d&group_children=%d%s").formatted(encode(name + ", " + city), checkIn,
                        checkOut, adults, rooms, childAges.size(),
                        childAges.stream().map(age -> "&age=" + age).collect(Collectors.joining()));
    }

    static boolean isOutstation(Details details) {
        return details.distanceKm() != null && details.distanceKm() >= OUTSTATION_KM;
    }

    private static Site map(String place, String city) {
        return new Site("Google Maps", mapOf(place, city));
    }

    /** With photos and what guests say. */
    public static String mapOf(String place, String city) {
        return "https://www.google.com/maps/search/?api=1&query=" + encode(place + ", " + city);
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
