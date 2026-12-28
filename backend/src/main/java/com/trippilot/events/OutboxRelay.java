package com.trippilot.events;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves events from the outbox table to Kafka. An event is marked as published only after Kafka has
 * confirmed it, so it may be sent twice after a crash, but never lost.
 */
@Component
@ConditionalOnProperty("trippilot.events.enabled")
class OutboxRelay {

    record StoredEvent(Long id, String topic, String eventKey, String payload) { }

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH = 50;

    private final JdbcClient jdbc;
    private final KafkaTemplate<String, String> kafka;

    OutboxRelay(JdbcClient jdbc, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc;
        this.kafka = kafka;
    }

    /** The row locks make a second server wait, which keeps the events in order. */
    @Transactional
    @Scheduled(fixedDelayString = "${trippilot.events.poll-interval:1s}")
    public void publish() {
        List<StoredEvent> events = jdbc.sql("""
                SELECT id, topic, event_key, payload FROM outbox_events
                WHERE published_at IS NULL ORDER BY id LIMIT ? FOR UPDATE
                """).param(BATCH).query(StoredEvent.class).list();
        for (StoredEvent event : events) {
            if (!send(event)) {
                return;
            }
            // Codes and links do not stay in the database.
            jdbc.sql(event.topic().equals(Outbox.ACCOUNT_TOPIC) ? "DELETE FROM outbox_events WHERE id = ?"
                    : "UPDATE outbox_events SET published_at = CURRENT_TIMESTAMP WHERE id = ?")
                    .param(event.id()).update();
        }
    }

    private boolean send(StoredEvent event) {
        try {
            kafka.send(event.topic(), event.eventKey(), event.payload()).get(10, TimeUnit.SECONDS);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException | RuntimeException e) {
            log.warn("Event {} was not published and will be sent again: {}", event.id(), e.getMessage());
            return false;
        }
    }

    @Bean
    static NewTopic bookingTopic() {
        return TopicBuilder.name(Outbox.BOOKING_TOPIC).partitions(3).build();
    }

    @Bean
    static NewTopic accountTopic() {
        return TopicBuilder.name(Outbox.ACCOUNT_TOPIC).partitions(3)
                .config(TopicConfig.RETENTION_MS_CONFIG, Long.toString(TimeUnit.DAYS.toMillis(1))).build();
    }

    @Bean
    static NewTopic tripTopic() {
        return TopicBuilder.name(Outbox.TRIP_TOPIC).partitions(3).build();
    }
}
