package com.trippilot.booking;

import java.math.BigDecimal;

/** Published inside the application when a checkout is confirmed or cancelled. */
public record CheckoutFinished(Long checkoutId, Long tripId, Long paidBy, BigDecimal total, boolean confirmed) {
}
