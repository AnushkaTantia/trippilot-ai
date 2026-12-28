package com.trippilot.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import com.trippilot.integration.MySqlTest;

class OutboxRelayIntegrationTest extends MySqlTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private Outbox outbox;

    @Autowired
    private TransactionTemplate transaction;

    @Test
    @SuppressWarnings("unchecked")
    void eventsAreKeptUntilKafkaConfirmsThemAndThenSentOnlyOnce() throws Exception {
        long trip = approveTrip(register());
        jdbc.sql("DELETE FROM outbox_events").update();
        transaction.executeWithoutResult(status ->
                outbox.add(Outbox.TRIP_TOPIC, "First", trip, Map.of("amount", 5)));
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        OutboxRelay relay = new OutboxRelay(jdbc, kafka);

        when(kafka.send(any(), any(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka is down")));
        relay.publish();
        assertThat(waiting()).isEqualTo(1);

        when(kafka.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        relay.publish();
        relay.publish();
        assertThat(waiting()).isZero();
        verify(kafka, times(2)).send(eq("trip.events"), eq("trip-" + trip), contains("\"First\""));
    }

    @Test
    @SuppressWarnings("unchecked")
    void codesAndLinksAreDeletedOnceTheyAreSent() throws Exception {
        String email = register();
        assertThat(emailed(email, "code")).isNotEmpty();
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(kafka.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        OutboxRelay relay = new OutboxRelay(jdbc, kafka);
        while (waiting() > 0) {
            relay.publish();
        }
        assertThat(emailed(email, "code")).isEmpty();
    }

    private int waiting() {
        return jdbc.sql("SELECT COUNT(*) FROM outbox_events WHERE published_at IS NULL")
                .query(Integer.class).single();
    }
}
