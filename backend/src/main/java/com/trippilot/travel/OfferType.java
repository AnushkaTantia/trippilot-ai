package com.trippilot.travel;

public enum OfferType {
    FLIGHT, TRAIN, BUS, HOTEL, CAB, RESTAURANT;

    /** Leaves at a fixed time, whether you are there or not. */
    public boolean hasTimetable() {
        return this == FLIGHT || this == TRAIN || this == BUS;
    }
}
