package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.trippilot.planning.plan.PlanRequest.Comfort;
import com.trippilot.travel.OfferType;

/** What people can choose from for one plan, the best for them first. */
public record TripOptions(List<JourneyOption> outbound, List<JourneyOption> inbound, List<HotelOption> hotels) {

    /**
     * One train, bus, flight or ride.
     *
     * @param doorToDoorMinutes with the ways to and from the station, bus stand or airport, and the time to wait there
     * @param priceUrl          a website with real prices, if it can be opened with this journey filled in
     */
    public record JourneyOption(OfferType type, String from, String to, LocalDateTime departure, LocalDateTime arrival,
            long minutes, long doorToDoorMinutes, String priceUrl, List<Fare> fares) { }

    /** The price for everybody in one class of a train or bus, or in one kind of car. */
    public record Fare(String key, String name, BigDecimal price, boolean chosen) { }

    /** @param stepFree only true if the map says so */
    public record HotelOption(String id, String name, double kilometres, Comfort comfort, LocalDate checkIn,
            LocalDate checkOut, int nights, int rooms, BigDecimal perNight, BigDecimal price, boolean stepFree,
            String priceUrl, boolean chosen) { }
}
