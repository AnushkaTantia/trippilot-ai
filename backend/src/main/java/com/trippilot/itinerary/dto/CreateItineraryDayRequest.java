package com.trippilot.itinerary.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class CreateItineraryDayRequest {

    @NotNull(message = "Day number is required")
    @Positive(message = "Day number must be positive")
    private Integer dayNumber;

    private LocalDate itineraryDate;

    @Size(max = 200, message = "Day title cannot exceed 200 characters")
    private String title;

    private String description;

    @DecimalMin(value = "0.0", inclusive = true)
    @Digits(integer = 10, fraction = 2)
    private BigDecimal estimatedCost;

    @Valid
    private List<CreateItineraryItemRequest> items;

    // Getters and setters

    public Integer getDayNumber() {
        return dayNumber;
    }

    public void setDayNumber(Integer dayNumber) {
        this.dayNumber = dayNumber;
    }

    public LocalDate getItineraryDate() {
        return itineraryDate;
    }

    public void setItineraryDate(LocalDate itineraryDate) {
        this.itineraryDate = itineraryDate;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getEstimatedCost() {
        return estimatedCost;
    }

    public void setEstimatedCost(BigDecimal estimatedCost) {
        this.estimatedCost = estimatedCost;
    }

    public List<CreateItineraryItemRequest> getItems() {
        return items;
    }

    public void setItems(List<CreateItineraryItemRequest> items) {
        this.items = items;
    }
}