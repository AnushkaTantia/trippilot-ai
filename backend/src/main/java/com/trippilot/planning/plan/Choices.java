package com.trippilot.planning.plan;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What people decided themselves. TripPilot chooses everything that is null. */
public record Choices(
        @JsonPropertyDescription("Way there. OWN if they have a ticket or go in their own car. Never make up other values.")
        @Size(max = 120) String outbound,
        @JsonPropertyDescription("Way back. OWN if they have a ticket or go in their own car. Never make up other values.")
        @Size(max = 120) String inbound,
        @JsonPropertyDescription("OWN if they have a place to stay. Never make up other values.")
        @Size(max = 120) String hotel,
        @JsonPropertyDescription("When they reach the destination, if outbound is OWN")
        LocalDateTime arriveAt,
        @JsonPropertyDescription("When they leave the destination, if inbound is OWN")
        LocalDateTime leaveAt,
        @JsonPropertyDescription("What they take care of themselves, so that it is not planned and not in the costs")
        @Size(max = 2) List<@NotNull Skip> skip,
        @JsonPropertyDescription("The days as the traveller arranged them by hand. Repeat them exactly, or leave them out to plan the days again. Never make them up.")
        @Size(max = 15) List<@NotNull @Valid DayPlan> days) {

    public enum Skip { CABS, FOOD }

    /** They take care of it themselves. */
    static final String OWN = "OWN";
    static final Choices NONE = new Choices(null, null, null, null, null, null);
    private static final int USUAL_ARRIVAL_HOUR = 12;
    private static final int USUAL_DEPARTURE_HOUR = 15;

    public Choices {
        outbound = textOrNull(outbound);
        inbound = textOrNull(inbound);
        hotel = textOrNull(hotel);
        skip = skip == null ? List.of() : List.copyOf(skip);
        days = days == null ? List.of() : List.copyOf(days);
    }

    Choices(String outbound, String inbound, String hotel, LocalDateTime arriveAt, LocalDateTime leaveAt,
            List<Skip> skip) {
        this(outbound, inbound, hotel, arriveAt, leaveAt, skip, null);
    }

    private static String textOrNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    boolean hasOwnWayThere() {
        return OWN.equals(outbound);
    }

    boolean hasOwnWayBack() {
        return OWN.equals(inbound);
    }

    /** From the first change by hand, all days stay as they are. */
    boolean hasOwnDays() {
        return !days.isEmpty();
    }

    boolean hasOwnPlace() {
        return OWN.equals(hotel);
    }

    boolean skips(Skip part) {
        return skip.contains(part);
    }

    LocalDateTime arrival(PlanRequest request) {
        return arriveAt == null ? request.startDate().atTime(USUAL_ARRIVAL_HOUR, 0) : arriveAt;
    }

    LocalDateTime departure(PlanRequest request) {
        return leaveAt == null ? request.endDate().atTime(USUAL_DEPARTURE_HOUR, 0) : leaveAt;
    }

    /** Trains and hotels belong to one place, but a car can go anywhere. */
    Choices forAnotherPlace() {
        return new Choices(null, null, null, null, null, skip);
    }
}
