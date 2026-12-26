package com.trippilot.disruption;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.trippilot.travel.OfferType;

/** Works out what has to change when a flight or train is late. */
final class DelayPlanner {

    /** LATER only changes the plan: hotels keep the room, so there is nothing to change with them. */
    enum Action { MOVE, CANCEL, SKIP, LATER }

    /** A booked cab or table, or something unbooked in the plan, such as a visit. */
    record Entry(Long bookingId, Long itemId, OfferType type, String title, LocalDateTime start) { }

    record Change(Action action, Long bookingId, Long itemId, String title, LocalDateTime from, LocalDateTime to) { }

    /** Getting off the train and to the hotel. */
    private static final Duration SETTLE_IN = Duration.ofMinutes(90);

    private DelayPlanner() {
    }

    /**
     * The first cab after arrival waits for the traveller. Anything else that would start before
     * they have settled in is moved too (day cabs), cancelled (tables) or skipped (visits).
     */
    static List<Change> plan(LocalDateTime arrival, int delayMinutes, List<Entry> entries) {
        LocalDateTime free = arrival.plusMinutes(delayMinutes).plus(SETTLE_IN);
        List<Change> changes = new ArrayList<>();
        for (Entry entry : entries) {
            // Check-in always follows the arrival, however long the ride to the hotel is.
            boolean affected = entry.type() == OfferType.HOTEL || entry.start().isBefore(free);
            if (entry.start().isBefore(arrival) || !affected) {
                continue;
            }
            if (entry.type() == OfferType.CAB) {
                changes.add(change(Action.MOVE, entry, entry.start().plusMinutes(delayMinutes)));
            } else if (entry.type() == OfferType.HOTEL) {
                changes.add(change(Action.LATER, entry, entry.start().plusMinutes(delayMinutes)));
            } else if (entry.type() == OfferType.RESTAURANT) {
                changes.add(change(Action.CANCEL, entry, null));
            } else if (entry.type() == null) {
                changes.add(change(Action.SKIP, entry, null));
            }
        }
        return changes;
    }

    private static Change change(Action action, Entry entry, LocalDateTime to) {
        return new Change(action, entry.bookingId(), entry.itemId(), entry.title(), entry.start(), to);
    }
}
