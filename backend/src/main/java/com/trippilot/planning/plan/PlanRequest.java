package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.trippilot.places.PlaceKind;
import com.trippilot.travel.Party;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Everything needed to build a door-to-door plan. */
public record PlanRequest(
        @NotBlank @Size(max = 150) String origin,
        @NotBlank @Size(max = 150) String destination,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @Min(1) @Max(12) int travelers,
        @DecimalMin("0") BigDecimal budget,
        Transport transport,
        Comfort comfort,
        Pace pace,
        @Size(max = 6) List<PlaceKind> interests,
        @Size(max = 20) List<String> includePlaceIds,
        @Size(max = 50) List<String> excludePlaceIds,
        @Valid Needs needs,
        @Valid Choices choices) {

    /** ROAD is a cab or their own car. */
    public enum Transport { ANY, TRAIN, FLIGHT, BUS, ROAD }

    public enum Comfort { BUDGET, STANDARD, PREMIUM }

    public enum Pace {
        RELAXED(2), MODERATE(3), PACKED(4);

        final int visitsPerDay;

        Pace(int visitsPerDay) {
            this.visitsPerDay = visitsPerDay;
        }
    }

    public PlanRequest(String origin, String destination, LocalDate startDate, LocalDate endDate, int travelers,
            BigDecimal budget, Transport transport, Comfort comfort, Pace pace, List<PlaceKind> interests,
            List<String> includePlaceIds, List<String> excludePlaceIds) {
        this(origin, destination, startDate, endDate, travelers, budget, transport, comfort, pace, interests,
                includePlaceIds, excludePlaceIds, null, null);
    }

    public PlanRequest {
        transport = transport == null ? Transport.ANY : transport;
        comfort = comfort == null ? Comfort.STANDARD : comfort;
        pace = pace == null ? Pace.MODERATE : pace;
        interests = interests == null ? List.of() : List.copyOf(interests);
        includePlaceIds = includePlaceIds == null ? List.of() : List.copyOf(includePlaceIds);
        excludePlaceIds = excludePlaceIds == null ? List.of() : List.copyOf(excludePlaceIds);
        needs = needs == null ? Needs.NONE : needs;
        choices = choices == null ? Choices.NONE : choices;
    }

    Party party() {
        return new Party(travelers, needs.childAges());
    }

    int visitsPerDay() {
        return needs.wantsCalmDays() ? Math.max(Pace.RELAXED.visitsPerDay, pace.visitsPerDay - 1) : pace.visitsPerDay;
    }

    /** The same trip to another place, without the sights that were chosen for this one. */
    public PlanRequest withDestination(String newDestination) {
        return new PlanRequest(origin, newDestination, startDate, endDate, travelers, budget, transport,
                comfort, pace, interests, List.of(), List.of(), needs, choices.forAnotherPlace());
    }

    public PlanRequest withChoices(Choices newChoices) {
        return new PlanRequest(origin, destination, startDate, endDate, travelers, budget, transport,
                comfort, pace, interests, includePlaceIds, excludePlaceIds, needs, newChoices);
    }

    PlanRequest withTransport(Transport newTransport) {
        return new PlanRequest(origin, destination, startDate, endDate, travelers, budget, newTransport,
                comfort, pace, interests, includePlaceIds, excludePlaceIds, needs, choices);
    }

    PlanRequest withComfort(Comfort newComfort) {
        return new PlanRequest(origin, destination, startDate, endDate, travelers, budget, transport,
                newComfort, pace, interests, includePlaceIds, excludePlaceIds, needs, choices);
    }
}
