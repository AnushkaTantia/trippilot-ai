package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.trippilot.places.HotelInfo;
import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.PriceRange;
import com.trippilot.travel.TrainRide;

/** What people can choose from for one plan, the best for them first. */
public record TripOptions(List<JourneyOption> outbound, List<JourneyOption> inbound, List<HotelOption> hotels) {

    /**
     * One train, bus, flight or ride.
     *
     * @param doorToDoorMinutes with the ways to and from the station, bus stand or airport, and the time to wait there
     * @param priceUrl          a website with real prices, if it can be opened with this journey filled in
     * @param trains            empty for everything else, two if people have to change
     * @param isDirect          false if people have to change
     */
    public record JourneyOption(OfferType type, String from, String to, LocalDateTime departure, LocalDateTime arrival,
            long minutes, long doorToDoorMinutes, String priceUrl, List<TrainRide> trains, boolean isDirect,
            List<Fare> fares) { }

    /**
     * The price for everybody in one class of a train or bus, or in one kind of car.
     *
     * @param range null if the price is exact
     */
    public record Fare(String key, String name, BigDecimal price, PriceRange range, boolean chosen) { }

    /**
     * @param comfortKnown false for most hotels, whose names say nothing about it
     * @param range        for the whole stay, null if the price is exact
     * @param stepFree     only true if the map says so
     * @param about        null if the map knows only the name
     * @param reviewsUrl   photos and what guests say, which only other websites have
     */
    public record HotelOption(String id, String name, double kilometres, Comfort comfort, boolean comfortKnown,
            LocalDate checkIn, LocalDate checkOut, int nights, int rooms, BigDecimal perNight, BigDecimal price,
            PriceRange range, boolean stepFree, HotelInfo about, String priceUrl, String reviewsUrl, boolean chosen) { }
}
