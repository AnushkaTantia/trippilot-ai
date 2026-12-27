package com.trippilot.booking;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.trippilot.booking.payment.PaymentGateway;
import com.trippilot.common.provider.ProviderException;
import com.trippilot.events.Outbox;
import com.trippilot.travel.BookingGateway;
import com.trippilot.travel.OfferType;
import com.trippilot.travel.OfferUnavailableException;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.repository.TripRepository;

import jakarta.annotation.PreDestroy;

/**
 * The booking saga. There is no transaction across several providers, so each booking is a step
 * whose result is saved before the next one starts. If a step cannot be done, the finished ones are
 * undone and the payment is refunded.
 *
 * <p>All progress is in the database. If the server stops half-way, another run picks the checkout
 * up again, and idempotency keys make it safe to repeat the step that was interrupted.
 */
@Service
public class BookingProcess {

    static final int MAX_BOOKING_ATTEMPTS = 5;
    private static final Duration LEASE = Duration.ofMinutes(3);
    private static final int BATCH = 10;

    private static final Logger log = LoggerFactory.getLogger(BookingProcess.class);

    private final CheckoutRepository checkouts;
    private final BookingRepository bookings;
    private final TripRepository trips;
    private final BookingGateway providers;
    private final PaymentGateway payments;
    private final Outbox outbox;
    private final ApplicationEventPublisher application;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    public BookingProcess(CheckoutRepository checkouts, BookingRepository bookings, TripRepository trips,
            BookingGateway providers, PaymentGateway payments, Outbox outbox,
            ApplicationEventPublisher application, TransactionTemplate transaction, Clock clock) {
        this.checkouts = checkouts;
        this.bookings = bookings;
        this.trips = trips;
        this.providers = providers;
        this.payments = payments;
        this.outbox = outbox;
        this.application = application;
        this.transaction = transaction;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${trippilot.booking.poll-interval:1s}")
    void runDueCheckouts() {
        checkouts.findDue(now(), Limit.of(BATCH)).forEach(id -> workers.execute(() -> run(id)));
    }

    /** Works on one checkout until it is finished or has to wait. */
    void run(Long checkoutId) {
        Integer claimed = transaction.execute(status ->
                checkouts.claim(checkoutId, now(), now().plus(LEASE)));
        if (claimed == null || claimed == 0) {
            return;
        }
        try {
            while (step(checkouts.findById(checkoutId).orElseThrow())) {
                // Keep going: every step has saved its own result.
            }
        } catch (RuntimeException e) {
            if (e instanceof ProviderException) {
                log.warn("Checkout {} will be tried again: {}", checkoutId, e.getMessage());
            } else {
                log.error("Checkout {} failed unexpectedly and will be tried again", checkoutId, e);
            }
            tryAgainLater(checkoutId);
        }
    }

    /** Does the next thing. Returns false when there is nothing more to do now. */
    private boolean step(Checkout checkout) {
        return switch (checkout.getStatus()) {
            case PENDING_PAYMENT -> {
                update(checkout.getId(), current -> {
                    // The payment may have arrived a moment ago.
                    if (current.getStatus() == CheckoutStatus.PENDING_PAYMENT) {
                        finish(current, CheckoutStatus.EXPIRED, Trip.PLANNING, null);
                    }
                });
                yield false;
            }
            case PAID -> {
                update(checkout.getId(), current -> current.moveTo(CheckoutStatus.BOOKING));
                yield true;
            }
            case BOOKING -> bookNext(checkout);
            case COMPENSATING -> undoNext(checkout, CheckoutStatus.REFUNDED, Trip.PLANNING, "BookingFailed");
            case CANCELLING -> undoNext(checkout, CheckoutStatus.CANCELLED, Trip.CANCELLED, "BookingCancelled");
            case CONFIRMED, EXPIRED, REFUNDED, CANCELLED -> false;
        };
    }

    private boolean bookNext(Checkout checkout) {
        Booking next = bookingsOf(checkout).stream()
                .filter(booking -> booking.getStatus() == Booking.Status.PENDING).findFirst().orElse(null);
        if (next == null) {
            update(checkout.getId(), current ->
                    finish(current, CheckoutStatus.CONFIRMED, Trip.BOOKED, "BookingConfirmed"));
            return false;
        }
        try {
            String reference = providers.book(next.getProviderOfferId(), next.idempotencyKey());
            save(next.getId(), booking -> {
                booking.setProviderReference(reference);
                booking.setStatus(Booking.Status.BOOKED);
            });
            update(checkout.getId(), current -> current.setAttempts(0));
        } catch (OfferUnavailableException e) {
            save(next.getId(), booking -> booking.setStatus(Booking.Status.FAILED));
            giveUp(checkout, next.getTitle() + " is no longer available.");
        } catch (ProviderException e) {
            if (checkout.getAttempts() + 1 < MAX_BOOKING_ATTEMPTS) {
                throw e;
            }
            // It stays PENDING: we do not know whether the provider booked it, so it is cancelled too.
            giveUp(checkout, "We could not reach the provider for " + next.getTitle() + ".");
        }
        return true;
    }

    private void giveUp(Checkout checkout, String reason) {
        update(checkout.getId(), current -> {
            current.setFailureReason(reason);
            current.moveTo(CheckoutStatus.COMPENSATING);
        });
    }

    /** Cancels in reverse order, then refunds. Unlike booking, this never gives up. */
    private boolean undoNext(Checkout checkout, CheckoutStatus end, String tripStatus, String event) {
        Booking next = bookingsOf(checkout).reversed().stream()
                .filter(booking -> booking.getStatus() == Booking.Status.BOOKED
                        || booking.getStatus() == Booking.Status.PENDING)
                .findFirst().orElse(null);
        if (next != null) {
            providers.cancel(next.idempotencyKey());
            save(next.getId(), booking -> booking.setStatus(Booking.Status.CANCELLED));
            return true;
        }
        String refundId = payments.refund(checkout.getPaymentId(), checkout.getTotal());
        update(checkout.getId(), current -> {
            current.setRefundId(refundId);
            finish(current, end, tripStatus, event);
        });
        return false;
    }

    private void finish(Checkout checkout, CheckoutStatus end, String tripStatus, String event) {
        checkout.moveTo(end);
        checkout.setNextRunAt(null);
        if (checkout.getTripId() == null) {
            // A late payment was refunded after the trip had been deleted. There is nobody left to tell.
            return;
        }
        // A payment that came too late must not change a trip that has been booked since.
        boolean replaced = checkouts.findFirstByTripIdOrderByIdDesc(checkout.getTripId())
                .filter(latest -> !latest.getId().equals(checkout.getId())).isPresent();
        if (!replaced) {
            trips.findById(checkout.getTripId()).orElseThrow().setStatus(tripStatus);
        }
        if (end == CheckoutStatus.CONFIRMED || end == CheckoutStatus.CANCELLED) {
            application.publishEvent(new CheckoutFinished(checkout.getId(), checkout.getTripId(),
                    checkout.getUserId(), checkout.getTotal(), end == CheckoutStatus.CONFIRMED));
        }
        if (event != null) {
            outbox.add(Outbox.BOOKING_TOPIC, event, checkout.getTripId(), Map.of(
                    "amount", checkout.getTotal(),
                    "reason", checkout.getFailureReason() == null ? "" : checkout.getFailureReason(),
                    "departures", departures(checkout)));
        }
    }

    /** So that travellers can be reminded. */
    private List<Map<String, String>> departures(Checkout checkout) {
        return bookingsOf(checkout).stream()
                .filter(booking -> booking.getType() == OfferType.FLIGHT || booking.getType() == OfferType.TRAIN)
                .map(booking -> Map.of("title", booking.getTitle(), "startsAt", booking.getStartsAt().toString()))
                .toList();
    }

    private void tryAgainLater(Long checkoutId) {
        update(checkoutId, checkout -> {
            checkout.setAttempts(checkout.getAttempts() + 1);
            long seconds = Math.min(300, 5L << Math.min(checkout.getAttempts(), 6));
            checkout.setNextRunAt(now().plusSeconds(seconds));
        });
    }

    private List<Booking> bookingsOf(Checkout checkout) {
        return bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(checkout.getId());
    }

    private void update(Long checkoutId, Consumer<Checkout> change) {
        transaction.executeWithoutResult(status -> change.accept(checkouts.lock(checkoutId).orElseThrow()));
    }

    private void save(Long bookingId, Consumer<Booking> change) {
        transaction.executeWithoutResult(status -> change.accept(bookings.findById(bookingId).orElseThrow()));
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    @PreDestroy
    void stop() {
        workers.shutdown();
    }
}
