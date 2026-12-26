package com.trippilot.booking.payment;

/** The payment could not be verified. */
public class PaymentRejectedException extends IllegalArgumentException {

    public PaymentRejectedException(String message) {
        super(message);
    }
}
