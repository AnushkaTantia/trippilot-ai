package com.trippilot.booking;

import java.math.BigDecimal;

/**
 * Published inside the application when a checkout is confirmed, and when some or all of it was cancelled.
 *
 * @param cost      what was paid, less all refunds
 * @param confirmed whether anything is still booked
 */
public record CheckoutFinished(Long checkoutId, Long tripId, Long paidBy, BigDecimal cost, boolean confirmed) {
}
