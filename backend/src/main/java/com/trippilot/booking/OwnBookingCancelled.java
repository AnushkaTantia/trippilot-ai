package com.trippilot.booking;

import java.math.BigDecimal;

/** Published when a booking of another website was cancelled there. {@code lost} is what did not come back. */
public record OwnBookingCancelled(Long tripId, Long paidBy, String title, BigDecimal lost) {
}
