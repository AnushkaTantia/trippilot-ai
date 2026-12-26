package com.trippilot.booking.payment;

import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.trippilot.common.provider.ProviderCalls;

@Configuration
class PaymentConfig {

    @Bean
    PaymentGateway paymentGateway(ProviderCalls calls,
            @Value("${razorpay.base-url}") String baseUrl,
            @Value("${razorpay.key-id}") String keyId,
            @Value("${razorpay.key-secret}") String keySecret) {
        if (keyId.isBlank() || keySecret.isBlank()) {
            LoggerFactory.getLogger(PaymentConfig.class).warn("Razorpay keys are not set: using demo payments");
            return new DemoPaymentGateway();
        }
        // The bookings are simulated, so taking real money for them must be impossible.
        if (!keyId.startsWith("rzp_test_")) {
            throw new IllegalStateException("Only Razorpay test keys (rzp_test_...) are allowed");
        }
        return new RazorpayGateway(baseUrl, keyId, keySecret, calls);
    }
}
