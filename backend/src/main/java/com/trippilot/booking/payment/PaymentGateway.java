package com.trippilot.booking.payment;

import java.math.BigDecimal;

public interface PaymentGateway {

    /** RAZORPAY or DEMO, so the browser knows which payment window to open. */
    String name();

    /** The key the browser needs to open the payment window. Not a secret. */
    String publicKey();

    String createOrder(Long checkoutId, BigDecimal amount, String currency);

    /** Checks a payment reported by the browser. Returns the amount that was really paid. */
    BigDecimal verifyPayment(String orderId, String paymentId, String signature);

    /** Pays everything back. Safe to repeat. Returns the refund id. */
    String refund(String paymentId, BigDecimal amount);
}
