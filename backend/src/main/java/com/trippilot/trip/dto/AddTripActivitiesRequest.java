
package com.trippilot.trip.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

public class AddTripActivitiesRequest {

    @NotEmpty
    @Size(max = 50)
    private List<@Valid CreateTripActivityRequest> activities;

    public AddTripActivitiesRequest() {
    }

    public List<CreateTripActivityRequest> getActivities() {
        return activities;
    }

    public void setActivities(List<CreateTripActivityRequest> activities) {
        this.activities = activities;
    }
}
