package com.trippilot.booking;

import java.util.Set;

/** The life of a checkout. Any move that is not listed here is a bug. */
public enum CheckoutStatus {
    PENDING_PAYMENT, EXPIRED, PAID, BOOKING, CONFIRMED,
    /** Something could not be booked: undo the rest and refund. */
    COMPENSATING, REFUNDED,
    /** The user cancelled one booking or all: undo them and pay back what the rules allow. */
    CANCELLING, CANCELLED;

    /** While in one of these, no other checkout may be started for the trip. */
    public static final Set<CheckoutStatus> ACTIVE =
            Set.of(PENDING_PAYMENT, PAID, BOOKING, CONFIRMED, COMPENSATING, CANCELLING);

    public boolean canMoveTo(CheckoutStatus next) {
        return switch (this) {
            case PENDING_PAYMENT -> next == PAID || next == EXPIRED;
            // The money arrived after we stopped waiting for it.
            case EXPIRED -> next == COMPENSATING;
            case PAID -> next == BOOKING;
            case BOOKING -> next == CONFIRMED || next == COMPENSATING;
            case CONFIRMED -> next == CANCELLING;
            case COMPENSATING -> next == REFUNDED;
            case CANCELLING -> next == CANCELLED || next == CONFIRMED;
            case REFUNDED, CANCELLED -> false;
        };
    }
}
