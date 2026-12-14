
package com.trippilot.itinerary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class CreateItineraryRequest {

    @NotBlank(message = "Itinerary title is required")
    @Size(max = 200, message = "Title cannot exceed 200 characters")
    private String title;

    private String summary;

    @NotBlank(message = "Currency is required")
    @Pattern(
        regexp = "^[A-Za-z]{3}$",
        message = "Currency must be a valid 3-letter currency code"
    )
    private String currency = "INR";

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }
}
