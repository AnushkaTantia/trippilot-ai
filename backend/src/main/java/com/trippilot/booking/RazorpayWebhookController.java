package com.trippilot.booking;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.trippilot.common.Hmac;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Razorpay tells us about payments here, even if the user closed the browser after paying. */
@RestController
class RazorpayWebhookController {

    private final CheckoutService checkouts;
    private final JsonMapper json;
    private final String secret;

    RazorpayWebhookController(CheckoutService checkouts, JsonMapper json,
            @Value("${razorpay.webhook-secret}") String secret) {
        this.checkouts = checkouts;
        this.json = json;
        this.secret = secret;
    }

    @PostMapping("/api/v1/webhooks/razorpay")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void receive(@RequestBody byte[] body,
            @RequestHeader(name = "X-Razorpay-Signature", required = false) String signature) {
        // The signature covers the exact bytes, so it is checked before the JSON is read.
        if (!Hmac.matches(body, secret, signature)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid signature");
        }
        JsonNode event = json.readTree(body);
        if ("payment.captured".equals(event.path("event").asString())) {
            JsonNode payment = event.path("payload").path("payment").path("entity");
            checkouts.paymentCaptured(payment.path("order_id").asString(), payment.path("id").asString(),
                    BigDecimal.valueOf(payment.path("amount").asLong(), 2));
        }
    }
}
