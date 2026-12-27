package com.trippilot.destination.dto;

import java.util.List;

import com.trippilot.places.PhotoService.Subject;
import com.trippilot.places.Point;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Sights in or near one town. The answer uses the ids that are sent here. */
public record PhotoSearchRequest(
        @NotBlank @Size(max = 120) String town,
        @NotEmpty @Size(max = 100) List<@NotNull @Valid Sight> sights) {

    public record Sight(
            @NotBlank @Size(max = 512) String id,
            @NotBlank @Size(max = 255) String name,
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude) {

        public Subject toSubject() {
            return new Subject(id, name.strip(), new Point(latitude, longitude));
        }
    }
}
