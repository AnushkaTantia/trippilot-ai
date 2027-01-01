package com.trippilot.booking.payment;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.trippilot.common.Hmac;
import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;

/** Razorpay in test mode. */
class RazorpayGateway implements PaymentGateway {

    record Order(String id) { }

    record Payment(String id, String order_id, long amount, long amount_refunded, String currency, String status) { }

    record Refund(String id) { }

    record Refunds(List<Refund> items) { }

    private static final String NAME = "Razorpay";

    private final RestClient client;
    private final ProviderCalls calls;
    private final String keyId;
    private final String keySecret;

    RazorpayGateway(String baseUrl, String keyId, String keySecret, ProviderCalls calls) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        // Buffering lets every request say how long it is. Some servers refuse those that do not.
        this.client = RestClient.builder().baseUrl(baseUrl)
                .requestFactory(new BufferingClientHttpRequestFactory(factory))
                .defaultHeaders(headers -> headers.setBasicAuth(keyId, keySecret)).build();
        this.calls = calls;
        this.keyId = keyId;
        this.keySecret = keySecret;
    }

    @Override
    public String name() {
        return "RAZORPAY";
    }

    @Override
    public String publicKey() {
        return keyId;
    }

    @Override
    public String createOrder(Long checkoutId, BigDecimal amount, String currency) {
        return call(() -> client.post().uri("/v1/orders")
                .body(Map.of("amount", paise(amount), "currency", currency, "receipt", "checkout-" + checkoutId))
                .retrieve().body(Order.class)).id();
    }

    @Override
    public BigDecimal verifyPayment(String orderId, String paymentId, String signature) {
        byte[] signed = (orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8);
        if (!Hmac.matches(signed, keySecret, signature)) {
            throw new PaymentRejectedException("The payment signature is not valid.");
        }
        Payment payment = payment(paymentId);
        if (!orderId.equals(payment.order_id())) {
            throw new PaymentRejectedException("The payment belongs to a different order.");
        }
        if ("authorized".equals(payment.status())) {
            Map<String, Object> all = Map.of("amount", payment.amount(), "currency", payment.currency());
            payment = call(() -> client.post().uri("/v1/payments/{id}/capture", paymentId).body(all)
                    .retrieve().body(Payment.class));
        }
        if (!"captured".equals(payment.status())) {
            throw new PaymentRejectedException("The payment is not complete yet.");
        }
        return BigDecimal.valueOf(payment.amount(), 2);
    }

    @Override
    public String refundUpTo(String paymentId, BigDecimal amount) {
        // Asking first makes a repeat harmless, even if the answer to the first refund was lost.
        long missing = paise(amount) - payment(paymentId).amount_refunded();
        if (missing <= 0) {
            return call(() -> client.get().uri("/v1/payments/{id}/refunds", paymentId)
                    .retrieve().body(Refunds.class)).items().getFirst().id();
        }
        // Not retried automatically: the next run of the booking process checks again first.
        try {
            return client.post().uri("/v1/payments/{id}/refund", paymentId)
                    .body(Map.of("amount", missing)).retrieve().body(Refund.class).id();
        } catch (org.springframework.web.client.RestClientException e) {
            throw new ProviderException(NAME + " could not refund the payment", e);
        }
    }

    private Payment payment(String paymentId) {
        return call(() -> client.get().uri("/v1/payments/{id}", paymentId).retrieve().body(Payment.class));
    }

    private <T> T call(Supplier<T> request) {
        try {
            T result = calls.call(NAME, request);
            if (result == null) {
                throw new ProviderException(NAME + " returned an empty response");
            }
            return result;
        } catch (RestClientResponseException e) {
            throw new ProviderException(NAME + " rejected the request (" + e.getStatusCode().value() + ")", e);
        }
    }

    private static long paise(BigDecimal rupees) {
        return rupees.movePointRight(2).longValueExact();
    }
}
