package com.trippilot.booking;

import java.math.BigDecimal;

/**
 * Published when a booking of another website was cancelled there, before it leaves the list.
 *
 * @param lost what did not come back
 */
public record OwnBookingCancelled(Long bookingId, Long tripId, Long paidBy, String title, BigDecimal lost) {
}
