package com.trippilot.booking.payment;

import java.math.BigDecimal;
import java.util.UUID;

import com.trippilot.common.Hmac;

import java.nio.charset.StandardCharsets;

/** Used when no Razorpay key is set, so the whole flow can be tried. No money is involved. */
class DemoPaymentGateway implements PaymentGateway {

    private final String secret = UUID.randomUUID().toString();

    @Override
    public String name() {
        return "DEMO";
    }

    @Override
    public String publicKey() {
        return "";
    }

    /** The amount is part of the signed order id, so it cannot be changed. */
    @Override
    public String createOrder(Long checkoutId, BigDecimal amount, String currency) {
        String order = "demo_" + checkoutId + "_" + amount.toPlainString();
        return order + "_" + Hmac.sign(order.getBytes(StandardCharsets.UTF_8), "order").substring(0, 8);
    }

    @Override
    public BigDecimal verifyPayment(String orderId, String paymentId, String signature) {
        if (!paymentId.startsWith("demo_pay_")) {
            throw new PaymentRejectedException("This is not a demo payment.");
        }
        return new BigDecimal(orderId.split("_")[2]);
    }

    @Override
    public String refundUpTo(String paymentId, BigDecimal amount) {
        return "demo_refund_" + Hmac.sign((paymentId + amount.toPlainString()).getBytes(StandardCharsets.UTF_8), secret).substring(0, 12);
    }
}
