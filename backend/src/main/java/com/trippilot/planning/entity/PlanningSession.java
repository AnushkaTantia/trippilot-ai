
package com.trippilot.planning.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "planning_sessions")
public class PlanningSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 40)
    private String status = "COLLECTING_INFORMATION";

    @Column(name = "initial_message", nullable = false, columnDefinition = "TEXT")
    private String initialMessage;

    @Column(columnDefinition = "json")
    private String requirements;

    @Column(name = "missing_information", columnDefinition = "json")
    private String missingInformation;

    @Column(name = "destination_preference", nullable = false, length = 40)
    private String destinationPreference = "OPEN_TO_SUGGESTIONS";

    /** The latest proposed TripPlan, as JSON. */
    @Column(columnDefinition = "json")
    private String proposal;

    @Column(name = "trip_id")
    private Long tripId;

    /** Set when this conversation changes an existing trip. */
    @Column(name = "changes_trip_id")
    private Long changesTripId;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getInitialMessage() {
        return initialMessage;
    }

    public void setInitialMessage(String initialMessage) {
        this.initialMessage = initialMessage;
    }

    public String getRequirements() {
        return requirements;
    }

    public void setRequirements(String requirements) {
        this.requirements = requirements;
    }

    public String getMissingInformation() {
        return missingInformation;
    }

    public void setMissingInformation(String missingInformation) {
        this.missingInformation = missingInformation;
    }

    public String getDestinationPreference() {
        return destinationPreference;
    }

    public void setDestinationPreference(String destinationPreference) {
        this.destinationPreference = destinationPreference;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public String getProposal() {
        return proposal;
    }

    public void setProposal(String proposal) {
        this.proposal = proposal;
    }

    public Long getChangesTripId() {
        return changesTripId;
    }

    public void setChangesTripId(Long changesTripId) {
        this.changesTripId = changesTripId;
    }

    public Long getTripId() {
        return tripId;
    }

    public void setTripId(Long tripId) {
        this.tripId = tripId;
    }
}
