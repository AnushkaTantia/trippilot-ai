package com.trippilot.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EmbeddedKafka(partitions = 1, topics = {"booking.events", "trip.events", "account.events", "booking.events-dlt"})
class NotificationServiceTest {

    @Autowired
    private KafkaTemplate<String, String> kafka;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EmailSender emails;

    @MockitoBean
    private JavaMailSender mail;

    private final String traveller = UUID.randomUUID() + "@example.com";

    @Test
    void anEventDeliveredTwiceNotifiesOnceAndABadMessageDoesNotBlockTheNext() throws Exception {
        String event = event("PaymentCaptured", "{\"amount\":1500.00}");
        kafka.send("booking.events", event).get();
        kafka.send("booking.events", event).get();
        kafka.send("booking.events", "not json").get();
        kafka.send("booking.events", event("BookingFailed", "{\"amount\":1500.00,\"reason\":\"Sold out.\"}")).get();
        waitUntil(() -> count("title = 'We could not book your trip'") == 1);

        assertThat(count("title = 'Payment received'")).isEqualTo(1);
        mvc.perform(get("/api/v1/notifications").with(jwt().jwt(token -> token.subject(traveller))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].read").value(false));
    }

    @Test
    void remindersStayHiddenUntilTheyAreDueAndGoAwayWhenTheTripIsCancelled() throws Exception {
        String departure = LocalDateTime.now().plusDays(5).withNano(0).toString();
        kafka.send("booking.events", event("BookingConfirmed",
                "{\"departures\":[{\"title\":\"Train to Kochi\",\"startsAt\":\"" + departure + "\"}]}")).get();
        waitUntil(() -> count("is_reminder") == 1);
        mvc.perform(get("/api/v1/notifications").with(jwt().jwt(token -> token.subject(traveller))))
                .andExpect(jsonPath("$.length()").value(1));

        kafka.send("booking.events", event("BookingItemCancelled", "{\"amount\":10,\"departures\":[]}")).get();
        waitUntil(() -> count("title = 'Part of your trip is cancelled'") == 1);
        assertThat(count("is_reminder")).as("the train was cancelled").isZero();

        kafka.send("booking.events", event("BookingCancelled", "{\"amount\":10}")).get();
        waitUntil(() -> count("title = 'Your trip is cancelled'") == 1);
        assertThat(count("is_reminder")).isZero();
    }

    @Test
    void remindersFollowWhatTravellersBookThemselves() throws Exception {
        String there = "{\"title\":\"Train to Puri\",\"startsAt\":\"" + LocalDateTime.now().plusDays(5).withNano(0) + "\"}";
        String back = "{\"title\":\"Train home\",\"startsAt\":\"" + LocalDateTime.now().plusDays(9).withNano(0) + "\"}";
        kafka.send("booking.events", event("OwnTravelChanged", "{\"departures\":[" + there + "]}")).get();
        kafka.send("booking.events", event("OwnTravelChanged", "{\"departures\":[" + there + "," + back + "]}")).get();
        waitUntil(() -> count("message LIKE 'Train home is tomorrow. Check the exact time%'") == 1);
        assertThat(count("is_reminder")).as("the first train is not reminded of twice").isEqualTo(2);

        kafka.send("booking.events", event("TripDeleted", "{}")).get();
        waitUntil(() -> count("is_reminder") == 0);
    }

    @Test
    void emailIsTriedAgainAfterAFailure() throws Exception {
        kafka.send("booking.events", event("PaymentCaptured", "{\"amount\":5}")).get();
        waitUntil(() -> count("email_status = 'PENDING'") == 1);

        doThrow(new MailSendException("down")).when(mail).send(any(SimpleMailMessage.class));
        emails.sendDueEmails();
        assertThat(count("email_status = 'PENDING' AND email_attempts = 1")).isEqualTo(1);

        org.mockito.Mockito.reset(mail);
        emails.sendDueEmails();
        assertThat(count("email_status = 'PENDING'")).as("waits before the next try").isEqualTo(1);
        jdbc.sql("UPDATE notifications SET email_retry_at = visible_at WHERE recipient = ?").param(traveller).update();
        emails.sendDueEmails();
        assertThat(count("email_status = 'SENT'")).isEqualTo(1);
        verify(mail, atLeastOnce()).send(any(SimpleMailMessage.class));
    }

    @Test
    void accountEmailsAreSentButNotShownOrKept() throws Exception {
        kafka.send("account.events", """
                {"eventId":"%s","type":"RegistrationCode","occurredAt":"2027-01-01T00:00:00Z","tripId":null,
                 "tripTitle":null,"recipients":[{"email":"%s","name":"traveller"}],"data":{"code":"012345"}}"""
                .formatted(UUID.randomUUID(), traveller)).get();
        waitUntil(() -> count("trip_id IS NULL") == 1);
        mvc.perform(get("/api/v1/notifications").with(jwt().jwt(token -> token.subject(traveller))))
                .andExpect(jsonPath("$.length()").value(0));

        emails.sendDueEmails();
        verify(mail).send(argThat((SimpleMailMessage message) -> traveller.equals(message.getTo()[0])
                && message.getSubject().equals("012345 is your TripPilot code")
                && message.getText().contains("30 minutes")));
        assertThat(count("TRUE")).isZero();
    }

    @Test
    void theOperatorCanAnswerTheWriterOfAMessage() throws Exception {
        String text = "x".repeat(2000);
        kafka.send("account.events", event("ContactMessage", """
                {"topic":"Complaint","reference":"TP-ABC2345","name":"Asha","replyTo":"asha@example.com","message":"%s"}"""
                .formatted(text)).replaceFirst("\"tripId\":\\d+", "\"tripId\":null")).get();
        waitUntil(() -> count("reply_to = 'asha@example.com'") == 1);
        emails.sendDueEmails();
        verify(mail).send(argThat((SimpleMailMessage message) -> "asha@example.com".equals(message.getReplyTo())
                && "Complaint TP-ABC2345 from Asha".equals(message.getSubject()) && message.getText().contains(text)));
    }

    @Test
    void messagesMoveWithTheAddressAndGoWithTheAccount() throws Exception {
        kafka.send("booking.events", event("PaymentCaptured", "{\"amount\":5}")).get();
        waitUntil(() -> count("title = 'Payment received'") == 1);
        String newAddress = "new-" + traveller;
        kafka.send("account.events", event("EmailChanged", "{\"email\":\"" + newAddress + "\"}")
                .replaceFirst("\"tripId\":\\d+", "\"tripId\":null")).get();
        waitUntil(() -> count("title = 'Your TripPilot email address was changed'") == 1);
        assertThat(count("title = 'Payment received'")).isZero();
        mvc.perform(get("/api/v1/notifications").with(jwt().jwt(token -> token.subject(newAddress))))
                .andExpect(jsonPath("$[0].title").value("Payment received"));

        kafka.send("account.events", event("AccountDeleted", "{}").replace(traveller, newAddress)
                .replaceFirst("\"tripId\":\\d+", "\"tripId\":null")).get();
        waitUntil(() -> jdbc.sql("SELECT GROUP_CONCAT(title) FROM notifications WHERE recipient = ?")
                .param(newAddress).query(String.class).optional().orElse("")
                .equals("Your TripPilot account is deleted"));
    }

    @Test
    void onlyTheWebAppMayCallFromABrowser() throws Exception {
        mvc.perform(options("/api/v1/notifications").header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/v1/notifications").header("Origin", "http://evil.example")
                .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
    }

    @Test
    void loginIsRequiredAndReadingOnlyAffectsYou() throws Exception {
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
        kafka.send("booking.events", event("PaymentCaptured", "{\"amount\":5}")).get();
        waitUntil(() -> count("NOT is_read") == 1);

        mvc.perform(post("/api/v1/notifications/read").with(jwt().jwt(token -> token.subject("other@example.com"))))
                .andExpect(status().isNoContent());
        assertThat(count("NOT is_read")).isEqualTo(1);
        mvc.perform(post("/api/v1/notifications/read").with(jwt().jwt(token -> token.subject(traveller))));
        assertThat(count("NOT is_read")).isZero();
    }

    private String event(String type, String data) {
        return """
                {"eventId":"%s","type":"%s","occurredAt":"2027-01-01T00:00:00Z","tripId":%d,"tripTitle":"Kochi trip",
                 "recipients":[{"email":"%s","name":"Asha"}],"data":%s}"""
                .formatted(UUID.randomUUID(), type, Math.abs(traveller.hashCode()), traveller, data);
    }

    private int count(String condition) {
        return jdbc.sql("SELECT COUNT(*) FROM notifications WHERE recipient = ? AND " + condition)
                .param(traveller).query(Integer.class).single();
    }

    private static void waitUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out waiting for Kafka").isLessThan(deadline);
            Thread.sleep(50);
        }
    }
}
