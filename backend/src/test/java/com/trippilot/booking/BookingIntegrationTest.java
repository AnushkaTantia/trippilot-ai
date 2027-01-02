package com.trippilot.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;

import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.trippilot.common.Hmac;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.integration.MySqlTest;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.OfferUnavailableException;

class BookingIntegrationTest extends MySqlTest {

    @Autowired
    private BookingProcess process;

    @Autowired
    private CheckoutService service;

    @Autowired
    private CheckoutRepository checkouts;

    @Autowired
    private BookingRepository bookings;

    @Autowired
    private JdbcClient jdbc;

    private String owner;
    private int trip;

    @BeforeEach
    void planATrip() throws Exception {
        owner = register();
        trip = approveTrip(owner);
    }

    @Test
    void payingBooksEverythingAndTellsTheTravellers() throws Exception {
        Long id = startCheckout("key");
        pay(id).andExpectStatus(200);
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CONFIRMED);
        assertThat(statuses(id)).containsOnly(Booking.Status.BOOKED);
        assertThat(tripStatus()).isEqualTo("BOOKED");
        assertThat(events()).containsExactly("PaymentCaptured", "BookingConfirmed");
        mvc.perform(delete("/api/v1/trips/{id}", trip).with(user(owner))).andExpect(status().isConflict());
    }

    @Test
    void aSoldOutHotelUndoesTheOtherBookingsAndRefunds() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        when(providers.book(any(), any())).thenAnswer(call -> {
            if (calls.incrementAndGet() == 4) {
                throw new OfferUnavailableException("sold out");
            }
            return "REF-" + call.getArgument(1);
        });
        Long id = startCheckout("key");
        pay(id);
        process.run(id);

        Checkout checkout = checkout(id);
        assertThat(checkout.getStatus()).isEqualTo(CheckoutStatus.REFUNDED);
        assertThat(checkout.getRefundId()).isNotNull();
        assertThat(checkout.getFailureReason()).contains("no longer available");
        assertThat(statuses(id)).containsOnlyOnce(Booking.Status.FAILED).doesNotContain(Booking.Status.BOOKED);
        assertThat(bookedKeys()).hasSize(4);
        assertThat(cancelledKeys()).containsAll(bookedKeys().subList(0, 3));
        assertThat(tripStatus()).isEqualTo("PLANNING");
        assertThat(events()).containsExactly("PaymentCaptured", "BookingFailed");
    }

    @Test
    void continuesWhereItStoppedWhenAProviderWasDown() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        when(providers.book(any(), any())).thenAnswer(call -> {
            if (calls.incrementAndGet() == 3) {
                throw new ProviderException("down");
            }
            return "REF-" + call.getArgument(1);
        });
        Long id = startCheckout("key");
        pay(id);
        process.run(id);
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.BOOKING);
        assertThat(checkout(id).getAttempts()).isEqualTo(1);

        makeDue(id);
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CONFIRMED);
        List<String> keys = bookedKeys();
        assertThat(keys.get(2)).as("the same key is used again").isEqualTo(keys.get(3));
        assertThat(new HashSet<>(keys)).hasSize(statuses(id).size());
    }

    @Test
    void givesUpAfterRepeatedTimeoutsAndCancelsTheUncertainBookingToo() throws Exception {
        when(providers.book(any(), any())).thenThrow(new ProviderException("timeout"));
        Long id = startCheckout("key");
        pay(id);
        for (int i = 0; i < BookingProcess.MAX_BOOKING_ATTEMPTS; i++) {
            makeDue(id);
            process.run(id);
        }

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.REFUNDED);
        assertThat(cancelledKeys()).contains(bookedKeys().getFirst());
    }

    @Test
    void onlyOneWorkerProcessesACheckout() throws Exception {
        Long id = startCheckout("key");
        pay(id);
        Thread other = Thread.ofVirtual().start(() -> process.run(id));
        process.run(id);
        other.join();
        makeDue(id);
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CONFIRMED);
        assertThat(bookedKeys()).doesNotHaveDuplicates();
    }

    @Test
    void repeatedRequestsAndPaymentsHaveNoExtraEffect() throws Exception {
        Long id = startCheckout("key");
        assertThat(startCheckout("key")).isEqualTo(id);
        assertThat(startCheckout("another tab")).isEqualTo(id);

        pay(id);
        pay(id).andExpectStatus(200);
        assertThat(events()).containsExactly("PaymentCaptured");

        mvc.perform(post("/api/v1/trips/{id}/checkouts", trip).header("Idempotency-Key", "new").with(user(owner)))
                .andExpect(status().isConflict());
    }

    @Test
    void aPaymentAfterTheDeadlineIsRefunded() throws Exception {
        Long id = startCheckout("key");
        makeDue(id);
        process.run(id);
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.EXPIRED);
        assertThat(tripStatus()).isEqualTo("PLANNING");

        pay(id);
        process.run(id);
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.REFUNDED);
        assertThat(checkout(id).getRefundId()).isNotNull();
    }

    @Test
    void cancellingUndoesEverythingAndRefunds() throws Exception {
        Long id = startCheckout("key");
        pay(id);
        process.run(id);
        cancel(id, null, "1").andExpect(status().isConflict());
        cancel(id, null, checkout(id).getTotal().toPlainString()).andExpect(status().isOk());
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CANCELLED);
        assertThat(statuses(id)).containsOnly(Booking.Status.CANCELLED);
        assertThat(checkout(id).getRefundedAmount()).isEqualByComparingTo(checkout(id).getTotal());
        assertThat(tripStatus()).isEqualTo("CANCELLED");
        verify(providers, atLeastOnce()).cancel(any());
        assertThat(sharedCost()).as("nothing is lost").isEmpty();
    }

    @Test
    void oneBookingCanBeCancelledWithItsCharge() throws Exception {
        Long id = startCheckout("key");
        pay(id);
        process.run(id);
        BigDecimal total = checkout(id).getTotal();
        List<Booking> booked = bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(id);
        Booking flight = booked.stream().filter(booking -> booking.getType() == OfferType.FLIGHT)
                .findFirst().orElseThrow();
        Booking hotel = booked.stream().filter(booking -> booking.getType() == OfferType.HOTEL)
                .findFirst().orElseThrow();

        // Bought long ago, so the flight is no longer free.
        jdbc.sql("UPDATE checkouts SET created_at = '2020-01-01' WHERE id = ?").param(id).update();
        BigDecimal charge = flight.getPrice().multiply(new BigDecimal("0.4")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal refund = flight.getPrice().subtract(charge);
        String view = body(mvc.perform(get("/api/v1/trips/{id}/booking", trip).with(user(owner))));
        assertThat(new BigDecimal(JsonPath.<List<Number>>read(view, "$.checkout.bookings[?(@.id == %d)].cancellation.refund"
                .formatted(flight.getId())).getFirst().toString())).isEqualByComparingTo(refund);

        cancel(id, flight.getId(), flight.getPrice().toPlainString()).andExpect(status().isConflict());
        cancel(id, flight.getId(), refund.toPlainString()).andExpect(status().isOk());
        cancel(id, hotel.getId(), hotel.getPrice().toPlainString()).andExpect(status().isConflict());
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CONFIRMED);
        assertThat(checkout(id).getRefundedAmount()).isEqualByComparingTo(refund);
        assertThat(statuses(id)).containsOnlyOnce(Booking.Status.CANCELLED).contains(Booking.Status.BOOKED);
        assertThat(cancelledKeys()).containsExactly(flight.idempotencyKey());
        assertThat(tripStatus()).isEqualTo("BOOKED");
        assertThat(events()).endsWith("BookingItemCancelled");
        assertThat(sharedCost()).containsExactly(total.subtract(refund));

        // Repeating it changes nothing, and the rest can still be cancelled.
        cancel(id, flight.getId(), "0").andExpect(status().isOk());
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CONFIRMED);
        cancel(id, hotel.getId(), hotel.getPrice().toPlainString()).andExpect(status().isOk());
        process.run(id);
        assertThat(checkout(id).getRefundedAmount()).isEqualByComparingTo(refund.add(hotel.getPrice()));
    }

    @Test
    void theChargeStaysACostWhenEverythingIsCancelled() throws Exception {
        Long id = startCheckout("key");
        pay(id);
        process.run(id);
        jdbc.sql("UPDATE checkouts SET created_at = '2020-01-01' WHERE id = ?").param(id).update();
        BigDecimal charges = bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(id).stream()
                .filter(booking -> booking.getType() == OfferType.FLIGHT)
                .map(flight -> flight.getPrice().multiply(new BigDecimal("0.4")).setScale(0, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        cancel(id, null, checkout(id).getTotal().subtract(charges).toPlainString()).andExpect(status().isOk());
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CANCELLED);
        assertThat(sharedCost()).hasSize(1).first().satisfies(cost -> assertThat(cost).isEqualByComparingTo(charges));
    }

    @Test
    void paymentRecordsOutliveTheTrip() throws Exception {
        Long id = startCheckout("key");
        pay(id);
        process.run(id);
        cancel(id, null, checkout(id).getTotal().toPlainString()).andExpect(status().isOk());
        process.run(id);
        mvc.perform(delete("/api/v1/trips/{id}", trip).with(user(owner))).andExpect(status().isNoContent());

        Checkout kept = checkout(id);
        assertThat(kept.getTripId()).isNull();
        assertThat(kept.getTripTitle()).contains("Kochi");
        assertThat(kept.getPaymentId()).isNotNull();
        assertThat(kept.getRefundId()).isNotNull();
        assertThat(statuses(id)).isNotEmpty();
    }

    @Test
    void aLatePaymentIsRefundedEvenIfTheTripIsGone() throws Exception {
        Long id = startCheckout("key");
        makeDue(id);
        process.run(id);
        mvc.perform(delete("/api/v1/trips/{id}", trip).with(user(owner))).andExpect(status().isNoContent());

        pay(id).andExpectStatus(200);
        process.run(id);
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.REFUNDED);
        assertThat(checkout(id).getRefundId()).isNotNull();
    }

    @Test
    void theRazorpayWebhookMustBeSigned() throws Exception {
        Long id = startCheckout("key");
        String event = """
                {"event":"payment.captured","payload":{"payment":{"entity":
                 {"id":"pay_1","order_id":"%s","amount":%d}}}}""".formatted(checkout(id).getOrderId(),
                checkout(id).getTotal().multiply(BigDecimal.valueOf(100)).longValueExact());

        webhook(event, "wrong").andExpectStatus(401);
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.PENDING_PAYMENT);

        webhook(event, Hmac.sign(event.getBytes(StandardCharsets.UTF_8), WEBHOOK_SECRET)).andExpectStatus(204);
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.PAID);
    }

    @Test
    void strangersCannotSeePayOrCancel() throws Exception {
        Long id = startCheckout("key");
        String stranger = register();

        mvc.perform(get("/api/v1/trips/{id}/booking", trip).with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/trips/{id}/checkouts", trip).header("Idempotency-Key", "x").with(user(stranger)))
                .andExpect(status().isNotFound());
        mvc.perform(json(post("/api/v1/checkouts/{id}/payment", id), "{\"paymentId\":\"demo_pay_1\"}")
                .with(user(stranger))).andExpect(status().isNotFound());
        mvc.perform(json(post("/api/v1/checkouts/{id}/cancel", id), "{}").with(user(stranger)))
                .andExpect(status().isNotFound());
    }

    @Test
    void expiredPricesMustBeRefreshedFirst() throws Exception {
        jdbc.sql("UPDATE travel_offers SET expires_at = '2020-01-01' WHERE trip_id = ?").param(trip).update();
        mvc.perform(post("/api/v1/trips/{id}/checkouts", trip).header("Idempotency-Key", "k").with(user(owner)))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/trips/{id}/booking", trip).with(user(owner)))
                .andExpect(jsonPath("$.pricesExpired").value(true));

        mvc.perform(post("/api/v1/planning/trips/{id}/refresh-prices", trip).with(user(owner)))
                .andExpect(status().isNoContent());
        startCheckout("k");
    }

    @Test
    void moneyCanBeGivenBackWithoutCancelling() throws Exception {
        Long id = startCheckout("key");
        assertThatThrownBy(() -> service.payBack(id, BigDecimal.TEN)).isInstanceOf(ConflictException.class);
        pay(id);
        process.run(id);
        BigDecimal total = checkout(id).getTotal();
        service.payBack(id, new BigDecimal("500"));
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CONFIRMED);
        assertThat(checkout(id).getNextRunAt()).isNull();
        assertThat(checkout(id).getRefundedAmount()).isEqualByComparingTo("500");
        assertThat(sharedCost()).containsExactly(total.subtract(new BigDecimal("500.00")));
        assertThat(events()).endsWith("MoneyReturned");
        assertThatThrownBy(() -> service.payBack(id, total)).isInstanceOf(IllegalArgumentException.class);

        // Whoever cancels later gets the rest, and never more than was paid.
        cancel(id, null, total.toPlainString()).andExpect(status().isOk());
        process.run(id);
        assertThat(checkout(id).getRefundedAmount()).isEqualByComparingTo(total);
        assertThat(service.canPayBack(checkout(id))).isZero();
    }

    @Test
    void weCanCancelWithoutTheUsualCharges() throws Exception {
        Long id = startCheckout("key");
        pay(id);
        process.run(id);
        jdbc.sql("UPDATE checkouts SET created_at = '2020-01-01' WHERE id = ?").param(id).update();
        service.cancelWithoutCharge(id);
        process.run(id);

        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CANCELLED);
        assertThat(checkout(id).getRefundedAmount()).isEqualByComparingTo(checkout(id).getTotal());
    }

    @Test
    void theRestOfACancelledBookingCanBePaidBackLater() throws Exception {
        Long id = startCheckout("key");
        pay(id);
        process.run(id);
        jdbc.sql("UPDATE bookings SET cancellation_charge = 100, status = 'CANCELLING' WHERE checkout_id = ?")
                .param(id).update();
        jdbc.sql("UPDATE checkouts SET status = 'CANCELLING', next_run_at = '2020-01-01' WHERE id = ?")
                .param(id).update();
        process.run(id);
        BigDecimal left = service.canPayBack(checkout(id));
        assertThat(left).isEqualByComparingTo(BigDecimal.valueOf(100L * statuses(id).size()));

        service.payBack(id, left);
        process.run(id);
        assertThat(checkout(id).getStatus()).isEqualTo(CheckoutStatus.CANCELLED);
        assertThat(checkout(id).getRefundedAmount()).isEqualByComparingTo(checkout(id).getTotal());
        assertThat(sharedCost()).isEmpty();
    }

    private ResultActions cancel(Long id, Long booking, String refund) throws Exception {
        String path = booking == null ? "/cancel" : "/bookings/" + booking + "/cancel";
        return mvc.perform(json(post("/api/v1/checkouts/" + id + path), "{\"refund\":%s}".formatted(refund))
                .with(user(owner)));
    }

    private List<BigDecimal> sharedCost() {
        return jdbc.sql("SELECT amount FROM trip_expenses WHERE trip_id = ?").param(trip).query(BigDecimal.class).list();
    }

    private Long startCheckout(String key) throws Exception {
        Integer id = JsonPath.read(body(mvc.perform(post("/api/v1/trips/{id}/checkouts", trip)
                .header("Idempotency-Key", key).with(user(owner))).andExpect(status().isCreated())), "$.id");
        return id.longValue();
    }

    private record Result(int status) {
        void andExpectStatus(int expected) {
            assertThat(status).isEqualTo(expected);
        }
    }

    private Result pay(Long id) throws Exception {
        return new Result(mvc.perform(json(post("/api/v1/checkouts/{id}/payment", id),
                "{\"paymentId\":\"demo_pay_1\"}").with(user(owner))).andReturn().getResponse().getStatus());
    }

    private Result webhook(String event, String signature) throws Exception {
        return new Result(mvc.perform(post("/api/v1/webhooks/razorpay").contentType(MediaType.APPLICATION_JSON)
                .header("X-Razorpay-Signature", signature).content(event)).andReturn().getResponse().getStatus());
    }

    private void makeDue(Long id) {
        jdbc.sql("UPDATE checkouts SET next_run_at = '2020-01-01' WHERE id = ? AND next_run_at IS NOT NULL")
                .param(id).update();
    }

    private Checkout checkout(Long id) {
        return checkouts.findById(id).orElseThrow();
    }

    private List<Booking.Status> statuses(Long id) {
        return bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(id).stream().map(Booking::getStatus).toList();
    }

    private String tripStatus() {
        return jdbc.sql("SELECT status FROM trips WHERE id = ?").param(trip).query(String.class).single();
    }

    private List<String> events() {
        return jdbc.sql("""
                SELECT JSON_UNQUOTE(JSON_EXTRACT(payload, '$.type')) FROM outbox_events
                WHERE event_key = ? ORDER BY id""").param("trip-" + trip).query(String.class).list();
    }

    private List<String> bookedKeys() {
        return keys("book", 1);
    }

    private Set<String> cancelledKeys() {
        return new HashSet<>(keys("cancel", 0));
    }

    private List<String> keys(String method, int argument) {
        return mockingDetails(providers).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals(method))
                .map(call -> (String) call.getArgument(argument)).toList();
    }
}
