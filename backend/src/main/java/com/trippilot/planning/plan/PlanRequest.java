package com.trippilot.planning.plan;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.trippilot.places.PlaceKind;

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
        @Size(max = 50) List<String> excludePlaceIds) {

    public enum Transport { ANY, TRAIN, FLIGHT, ROAD }

    public enum Comfort { BUDGET, STANDARD, PREMIUM }

    public enum Pace {
        RELAXED(2), MODERATE(3), PACKED(4);

        final int visitsPerDay;

        Pace(int visitsPerDay) {
            this.visitsPerDay = visitsPerDay;
        }
    }

    public PlanRequest {
        transport = transport == null ? Transport.ANY : transport;
        comfort = comfort == null ? Comfort.STANDARD : comfort;
        pace = pace == null ? Pace.MODERATE : pace;
        interests = interests == null ? List.of() : List.copyOf(interests);
        includePlaceIds = includePlaceIds == null ? List.of() : List.copyOf(includePlaceIds);
        excludePlaceIds = excludePlaceIds == null ? List.of() : List.copyOf(excludePlaceIds);
    }

    PlanRequest withTransport(Transport newTransport) {
        return new PlanRequest(origin, destination, startDate, endDate, travelers, budget, newTransport,
                comfort, pace, interests, includePlaceIds, excludePlaceIds);
    }

    PlanRequest withComfort(Comfort newComfort) {
        return new PlanRequest(origin, destination, startDate, endDate, travelers, budget, transport,
                newComfort, pace, interests, includePlaceIds, excludePlaceIds);
    }
}
