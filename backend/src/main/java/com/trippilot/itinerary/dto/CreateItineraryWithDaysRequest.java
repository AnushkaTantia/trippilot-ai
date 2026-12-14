package com.trippilot.itinerary.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public class CreateItineraryWithDaysRequest extends CreateItineraryRequest {

    @NotEmpty(message = "An itinerary must contain at least one day")
    @Size(max = 31, message = "An itinerary cannot contain more than 31 days")
    @Valid
    private List<CreateItineraryDayRequest> days;

    public List<CreateItineraryDayRequest> getDays() {
        return days;
    }

    public void setDays(List<CreateItineraryDayRequest> days) {
        this.days = days;
    }
}