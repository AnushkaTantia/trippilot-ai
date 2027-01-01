package com.trippilot.booking;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.trippilot.booking.OwnBookingService.TicketStatus;
import com.trippilot.travel.OfferType;

/**
 * What it costs to cancel. The rules for trains are those of the railway since April 2026, see docs/prices.md. All
 * others belong to the simulated companies of demo booking: real ones have their own, and only they know them.
 */
final class CancellationRules {

    /** @param startsAt and {@code boughtAt} in Indian time. {@code boughtAt} is null if nobody knows it. */
    record Ticket(OfferType type, String travelClass, int tickets, int travellers, int nights, BigDecimal price,
            LocalDateTime startsAt, LocalDateTime boughtAt, TicketStatus status) { }

    /** @param until when it becomes more expensive, or null if it stays like this */
    record Quote(BigDecimal charge, BigDecimal refund, String rule, LocalDateTime until) { }

    /** Until so many hours before the start, this part of the price is lost. */
    private record Step(int hours, double part, String rule) { }

    private static final Set<String> WITHOUT_AC = Set.of("SL", "2S", "FC");
    private static final double GST = 1.05;
    private static final int WAITING_LIST_FEE = 60;
    private static final int WAITING_LIST_MINUTES = 30;

    private static final List<Step> TRAIN = List.of(
            new Step(72, 0, "A fixed charge for each traveller, more than 72 hours before the train leaves"),
            new Step(24, 0.25, "A quarter of the fare, between 72 and 24 hours before the train leaves"),
            new Step(8, 0.5, "Half of the fare, between 24 and 8 hours before the train leaves"));
    private static final List<Step> FLIGHT = List.of(
            new Step(24, 0.4, "40% of the fare, more than 24 hours before the flight"));
    private static final List<Step> BUS = List.of(
            new Step(24, 0.1, "10% of the fare, more than 24 hours before the bus leaves"),
            new Step(6, 0.5, "Half of the fare, between 24 and 6 hours before the bus leaves"));
    private static final List<Step> CAB = List.of(
            new Step(4, 0, "Free until 4 hours before the ride"),
            new Step(0, 0.5, "Half of the price in the last 4 hours before the ride"));
    private static final int FREE_FLIGHT_HOURS = 48;
    private static final int FREE_FLIGHT_DAYS_AHEAD = 7;

    private CancellationRules() { }

    /** For a train ticket of the Indian Railways. Tatkal tickets are different: nothing comes back. */
    static Quote train(Ticket ticket, LocalDateTime now) {
        String code = code(ticket.travelClass());
        double gst = WITHOUT_AC.contains(code) ? 1 : GST;
        int people = ticket.travellers() * ticket.tickets();
        if (ticket.status() == TicketStatus.WAITING || ticket.status() == TicketStatus.RAC) {
            LocalDateTime last = ticket.startsAt().minusMinutes(WAITING_LIST_MINUTES);
            return now.isAfter(last) ? nothing(ticket, "Too late: less than 30 minutes before the train leaves")
                    : quote(ticket, WAITING_LIST_FEE * gst * people,
                            "A small fee for each traveller, because the ticket is not confirmed", last);
        }
        return byTime(ticket, now, TRAIN, fixed(code) * gst * people, "Less than 8 hours before the train leaves");
    }

    /** For everything that demo booking can book. */
    static Quote demo(Ticket ticket, LocalDateTime now) {
        return switch (ticket.type()) {
            case TRAIN -> train(ticket, now);
            case FLIGHT -> flight(ticket, now);
            case BUS -> byTime(ticket, now, BUS, 0, "Less than 6 hours before the bus leaves");
            case HOTEL -> byTime(ticket, now, List.of(new Step(48, 0, "Free until 48 hours before you check in"),
                    new Step(0, 1.0 / Math.max(1, ticket.nights()), "One night in the last 48 hours before you check in")),
                    0, "You could already check in");
            case CAB -> byTime(ticket, now, CAB, 0, "The ride has started");
            case RESTAURANT -> quote(ticket, 0, "Free", null);
        };
    }

    /** The government lets people think it over for 48 hours, if the flight is at least a week away. */
    private static Quote flight(Ticket ticket, LocalDateTime now) {
        LocalDateTime free = ticket.boughtAt() == null ? now : ticket.boughtAt().plusHours(FREE_FLIGHT_HOURS);
        return now.isBefore(free) && !now.isAfter(ticket.startsAt().minusDays(FREE_FLIGHT_DAYS_AHEAD))
                ? quote(ticket, 0, "Free in the first 48 hours after booking", free)
                : byTime(ticket, now, FLIGHT, 0, "Less than 24 hours before the flight");
    }

    private static Quote byTime(Ticket ticket, LocalDateTime now, List<Step> steps, double least, String tooLate) {
        for (Step step : steps) {
            LocalDateTime until = ticket.startsAt().minusHours(step.hours());
            if (now.isBefore(until)) {
                return quote(ticket, Math.max(least, ticket.price().doubleValue() * step.part()), step.rule(), until);
            }
        }
        return nothing(ticket, tooLate);
    }

    private static Quote nothing(Ticket ticket, String rule) {
        return new Quote(ticket.price(), BigDecimal.ZERO, rule, null);
    }

    private static Quote quote(Ticket ticket, double charge, String rule, LocalDateTime until) {
        BigDecimal rounded = BigDecimal.valueOf(charge).setScale(0, RoundingMode.HALF_UP).min(ticket.price());
        return new Quote(rounded, ticket.price().subtract(rounded), rule, until);
    }

    private static int fixed(String code) {
        return switch (code) {
            case "1A", "EC" -> 240;
            case "2A", "FC" -> 200;
            case "3A", "3E", "CC" -> 180;
            case "2S" -> 60;
            default -> 120;
        };
    }

    /** "3A" of "AC 3 Tier (3A)" */
    private static String code(String travelClass) {
        int open = travelClass == null ? -1 : travelClass.lastIndexOf('(');
        return open < 0 ? "SL" : travelClass.substring(open + 1, travelClass.length() - 1);
    }
}
