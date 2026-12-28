package com.trippilot.notification;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.FixedBackOff;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
class EventListener {

    private final NotificationStore store;
    private final JsonMapper json;

    EventListener(NotificationStore store, JsonMapper json) {
        this.store = store;
        this.json = json;
    }

    @KafkaListener(topics = {"booking.events", "trip.events", "account.events"})
    void receive(String message) {
        store.handle(json.readValue(message, TripEvent.class));
    }

    @Configuration
    static class ErrorHandling {

        /** One bad message must not block the ones behind it: after three tries it goes to a "-dlt" topic. */
        @Bean
        DefaultErrorHandler errorHandler(KafkaTemplate<Object, Object> kafka) {
            DefaultErrorHandler handler = new DefaultErrorHandler(
                    new DeadLetterPublishingRecoverer(kafka), new FixedBackOff(1000, 2));
            handler.addNotRetryableExceptions(JacksonException.class);
            return handler;
        }
    }
}
