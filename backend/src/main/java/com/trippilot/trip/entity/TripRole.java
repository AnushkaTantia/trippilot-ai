package com.trippilot.trip.entity;

public enum TripRole {
    /** Can do everything, including paying and deleting. */
    OWNER,
    /** Can change the plan. */
    EDITOR,
    /** Can look, comment and vote. */
    VIEWER
}
