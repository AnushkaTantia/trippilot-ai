package com.trippilot.booking;

import java.math.BigDecimal;

/** Published when a traveller records a booking made on another website. The amount is null if it is unknown. */
public record OwnBookingChanged(Long bookingId, Long tripId, Long paidBy, String title, BigDecimal amount) {
}
