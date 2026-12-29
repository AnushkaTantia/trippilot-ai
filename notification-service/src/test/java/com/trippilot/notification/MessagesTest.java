package com.trippilot.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class MessagesTest {

    private static TripEvent event(String type, Map<String, Object> data) {
        return new TripEvent("e1", type, Instant.EPOCH, 1L, "Goa, 4 days", List.of(), data);
    }

    @Test
    void amountsAreWrittenTheIndianWay() {
        assertThat(Messages.describe(event("PaymentCaptured", Map.of("amount", 131874.0))).orElseThrow().text())
                .isEqualTo("We received ₹1,31,874 for Goa, 4 days and are booking everything now.");
    }

    @Test
    void accountEmailsSayWhatToDoWhenItWasSomebodyElse() {
        for (String type : List.of("RegistrationCode", "AlreadyRegistered", "PasswordForgotten", "PasswordChanged",
                "EmailChanged", "ContactReceived")) {
            Map<String, Object> data = type.equals("RegistrationCode") ? Map.of("code", "012345")
                    : type.equals("ContactReceived") ? Map.of("reference", "TP-ABC2345")
                    : type.equals("EmailChanged") ? Map.of("email", "new@example.com")
                    : Map.of("link", "https://trips.example.com/page");
            String text = Messages.describe(event(type, data)).orElseThrow().text();
            assertThat(text).contains("If this was not you", data.values().iterator().next().toString())
                    .hasSizeLessThan(1000);
        }
    }

    @Test
    void unknownEventsAreIgnored() {
        assertThat(Messages.describe(event("SomethingNew", Map.of()))).isEmpty();
    }
}
