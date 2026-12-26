package com.trippilot.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.common.Hmac;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.integration.MySqlTest;
import com.trippilot.travel.OfferType;

class DisruptionIntegrationTest extends MySqlTest {

    @Autowired
    private BookingProcess process;

    @Autowired
    private BookingRepository bookings;

    @Autowired
    private JdbcClient jdbc;

    private String owner;
    private int trip;
    private Booking flight;
    private Booking cab;

    @BeforeEach
    void bookATrip() throws Exception {
        owner = register();
        trip = approveTrip(owner);
        Integer checkout = JsonPath.read(body(mvc.perform(post("/api/v1/trips/{id}/checkouts", trip)
                .header("Idempotency-Key", "key").with(user(owner)))), "$.id");
        mvc.perform(json(post("/api/v1/checkouts/{id}/payment", checkout), "{\"paymentId\":\"demo_pay_1\"}")
                .with(user(owner))).andExpect(status().isOk());
        process.run(checkout.longValue());

        List<Booking> all = bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(checkout.longValue());
        flight = all.stream().filter(booking -> booking.getType() == OfferType.FLIGHT).findFirst().orElseThrow();
        cab = all.stream().filter(booking -> booking.getType() == OfferType.CAB
                && booking.getStartsAt().isAfter(flight.getStartsAt())).findFirst().orElseThrow();
    }

    @Test
    void aDelayChangesNothingUntilItIsApproved() throws Exception {
        LocalDateTime planned = cab.getStartsAt();
        delay(UUID.randomUUID().toString(), 120, true);

        mvc.perform(get("/api/v1/trips/{id}/disruptions", trip).with(user(owner)))
                .andExpect(jsonPath("$[0].status").value("PROPOSED"))
                .andExpect(jsonPath("$[0].changes[0].action").value("MOVE"));
        verify(providers, never()).reschedule(any(), any());

        approve().andExpect(status().isNoContent());
        verify(providers).reschedule(cab.getProviderReference(), planned.plusMinutes(120));
        assertThat(bookings.findById(cab.getId()).orElseThrow().getStartsAt()).isEqualTo(planned.plusMinutes(120));
        approve().andExpect(status().isConflict());
    }

    @Test
    void theCheckInMovesWithTheArrival() throws Exception {
        LocalDateTime planned = checkIn();
        delay(UUID.randomUUID().toString(), 120, true);
        approve().andExpect(status().isNoContent());
        assertThat(checkIn()).isEqualTo(planned.plusMinutes(120));

        // Counted from the timetable again, not on top of the first delay.
        delay(UUID.randomUUID().toString(), 180, true);
        approve().andExpect(status().isNoContent());
        assertThat(checkIn()).isEqualTo(planned.plusMinutes(180));
    }

    private LocalDateTime checkIn() {
        return jdbc.sql("""
                SELECT TIMESTAMP(d.itinerary_date, i.start_time) FROM itinerary_items i
                JOIN itinerary_days d ON d.id = i.day_id
                JOIN bookings b ON b.travel_offer_id = i.travel_offer_id
                JOIN checkouts c ON c.id = b.checkout_id
                WHERE c.trip_id = ? AND b.type = 'HOTEL'
                """).param(trip).query(LocalDateTime.class).single();
    }

    @Test
    void repeatedMessagesCountOnceAndNewerOnesReplaceOlderOnes() throws Exception {
        String event = UUID.randomUUID().toString();
        delay(event, 60, true);
        delay(event, 60, true);
        mvc.perform(get("/api/v1/trips/{id}/disruptions", trip).with(user(owner)))
                .andExpect(jsonPath("$.length()").value(1));

        delay(UUID.randomUUID().toString(), 180, true);
        mvc.perform(get("/api/v1/trips/{id}/disruptions", trip).with(user(owner)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].changes[0].to").value(cab.getStartsAt().plusMinutes(180) + ":00"));
    }

    @Test
    void aProviderFailureLeavesTheProposalOpenForAnotherTry() throws Exception {
        delay(UUID.randomUUID().toString(), 120, true);
        doThrow(new ProviderException("down")).when(providers).reschedule(any(), any());
        approve().andExpect(status().isBadGateway());

        doNothing().when(providers).reschedule(any(), any());
        approve().andExpect(status().isNoContent());
        verify(providers, org.mockito.Mockito.atLeast(2)).reschedule(eq(cab.getProviderReference()), any());
    }

    @Test
    void unsignedMessagesAreRejected() throws Exception {
        delay(UUID.randomUUID().toString(), 120, false);
        mvc.perform(get("/api/v1/trips/{id}/disruptions", trip).with(user(owner)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    private org.springframework.test.web.servlet.ResultActions approve() throws Exception {
        int id = JsonPath.read(body(mvc.perform(get("/api/v1/trips/{id}/disruptions", trip).with(user(owner)))),
                "$[0].id");
        return mvc.perform(post("/api/v1/trips/{id}/disruptions/{d}/approve", trip, id).with(user(owner)));
    }

    private void delay(String event, int minutes, boolean signed) throws Exception {
        String message = "{\"eventId\":\"%s\",\"type\":\"DELAYED\",\"bookingReference\":\"%s\",\"delayMinutes\":%d}"
                .formatted(event, flight.getProviderReference(), minutes);
        String signature = Hmac.sign(message.getBytes(StandardCharsets.UTF_8), signed ? "dev-webhook-secret" : "x");
        mvc.perform(post("/api/v1/webhooks/providers").contentType(MediaType.APPLICATION_JSON)
                .header("X-Provider-Signature", signature).content(message))
                .andExpect(signed ? status().isNoContent() : status().isUnauthorized());
    }
}
