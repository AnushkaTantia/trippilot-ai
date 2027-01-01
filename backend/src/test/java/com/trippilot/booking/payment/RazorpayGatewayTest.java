package com.trippilot.booking.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.trippilot.common.Hmac;
import com.trippilot.common.provider.ProviderCalls;
import com.trippilot.common.provider.ProviderException;

/** Talks to a small copy of Razorpay, which remembers one payment of 2,500 rupees. */
class RazorpayGatewayTest {

    private static final String SECRET = "test-secret";

    private final List<String> requests = new ArrayList<>();
    private final List<String> lengths = new ArrayList<>();
    private HttpServer razorpay;
    private RazorpayGateway gateway;
    private String status = "captured";
    private long refunded;
    private boolean losesAnswers;

    @BeforeEach
    void start() throws IOException {
        razorpay = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        razorpay.createContext("/", this::answer);
        razorpay.start();
        gateway = new RazorpayGateway("http://127.0.0.1:" + razorpay.getAddress().getPort(), "rzp_test_key", SECRET,
                new ProviderCalls());
    }

    @AfterEach
    void stop() {
        razorpay.stop(0);
    }

    private synchronized void answer(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String request = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
        if (!exchange.getRequestMethod().equals("GET")) {
            requests.add(request + " " + body);
            lengths.add(exchange.getRequestHeaders().getFirst("Content-Length"));
        }
        String login = "Basic " + Base64.getEncoder().encodeToString(("rzp_test_key:" + SECRET).getBytes());
        String answer = !login.equals(exchange.getRequestHeaders().getFirst("Authorization")) ? null : switch (request) {
            case "POST /v1/orders" -> "{\"id\":\"order_1\",\"status\":\"created\"}";
            case "GET /v1/payments/pay_1" -> payment();
            case "POST /v1/payments/pay_1/capture" -> {
                status = "captured";
                yield payment();
            }
            case "POST /v1/payments/pay_1/refund" -> {
                refunded += Long.parseLong(body.replaceAll("\\D", ""));
                yield losesAnswers ? null : refund();
            }
            case "GET /v1/payments/pay_1/refunds" -> "{\"count\":1,\"items\":[" + refund() + "]}";
            default -> null;
        };
        byte[] bytes = (answer == null ? "{\"error\":{\"code\":\"BAD\"}}" : answer).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(answer == null ? 400 : 200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private String payment() {
        return """
                {"id":"pay_1","entity":"payment","order_id":"order_1","amount":250000,"amount_refunded":%d,
                 "currency":"INR","status":"%s","method":"upi"}""".formatted(refunded, status);
    }

    private String refund() {
        return "{\"id\":\"rfnd_%d\",\"amount\":%d,\"status\":\"processed\"}".formatted(refunded, refunded);
    }

    @Test
    void ordersAreInPaise() {
        assertThat(gateway.createOrder(7L, new BigDecimal("2500.50"), "INR")).isEqualTo("order_1");
        assertThat(requests.getFirst()).contains("\"amount\":250050", "\"currency\":\"INR\"", "checkout-7");
        assertThat(lengths).as("some servers refuse requests without it").doesNotContainNull();
    }

    @Test
    void acceptsAPaymentWithTheRightSignature() {
        assertThat(gateway.verifyPayment("order_1", "pay_1", signed("order_1", "pay_1"))).isEqualByComparingTo("2500");
        assertThat(requests).as("already captured").isEmpty();
    }

    @Test
    void takesThePaymentIfItIsOnlyReserved() {
        status = "authorized";
        assertThat(gateway.verifyPayment("order_1", "pay_1", signed("order_1", "pay_1"))).isEqualByComparingTo("2500");
        assertThat(requests).hasSize(1).first().asString().contains("/capture", "250000", "INR");
    }

    @Test
    void rejectsFalseForeignAndFailedPayments() {
        assertRejected("order_1", "0".repeat(64));
        assertRejected("order_1", null);
        // Signed, but the money was for something else
        assertRejected("order_2", signed("order_2", "pay_1"));
        status = "failed";
        assertRejected("order_1", signed("order_1", "pay_1"));
    }

    @Test
    void paysBackInPartsAndNeverTwice() {
        assertThat(gateway.refundUpTo("pay_1", BigDecimal.valueOf(1000))).isEqualTo("rfnd_100000");
        assertThat(gateway.refundUpTo("pay_1", BigDecimal.valueOf(1000))).isEqualTo("rfnd_100000");
        assertThat(refunded).isEqualTo(100_000);

        gateway.refundUpTo("pay_1", BigDecimal.valueOf(2500));
        assertThat(refunded).isEqualTo(250_000);
        assertThat(requests).hasSize(2);
    }

    @Test
    void aLostAnswerDoesNotPayBackTwice() {
        losesAnswers = true;
        assertThatThrownBy(() -> gateway.refundUpTo("pay_1", BigDecimal.valueOf(1000)))
                .isInstanceOf(ProviderException.class);
        gateway.refundUpTo("pay_1", BigDecimal.valueOf(1000));
        assertThat(refunded).isEqualTo(100_000);
    }

    @Test
    void neverWorksWithRealMoney() {
        assertThatThrownBy(() -> new PaymentConfig().paymentGateway(new ProviderCalls(), "http://localhost",
                "rzp_live_key", SECRET)).isInstanceOf(IllegalStateException.class).hasMessageContaining("rzp_test_");
        assertThat(new PaymentConfig().paymentGateway(new ProviderCalls(), "http://localhost", "", "").name())
                .isEqualTo("DEMO");
    }

    private void assertRejected(String order, String signature) {
        assertThatThrownBy(() -> gateway.verifyPayment(order, "pay_1", signature))
                .isInstanceOf(PaymentRejectedException.class);
    }

    private static String signed(String order, String payment) {
        return Hmac.sign((order + "|" + payment).getBytes(StandardCharsets.UTF_8), SECRET);
    }
}
