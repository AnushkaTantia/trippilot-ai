package com.trippilot.booking;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.trippilot.booking.CancellationRules.Quote;
import com.trippilot.booking.payment.PaymentGateway;
import com.trippilot.booking.payment.PaymentRejectedException;
import com.trippilot.common.exception.ConflictException;
import com.trippilot.common.exception.TripNotFoundException;
import com.trippilot.events.Outbox;
import com.trippilot.itinerary.entity.Itinerary;
import com.trippilot.itinerary.repository.ItineraryRepository;
import com.trippilot.travel.TravelOffer;
import com.trippilot.travel.TravelOfferRepository;
import com.trippilot.trip.entity.Trip;
import com.trippilot.trip.repository.TripRepository;
import com.trippilot.user.service.CurrentUser;

/** Starts checkouts, accepts payments and accepts cancellations. BookingProcess does the rest. */
@Service
public class CheckoutService {

    /**
     * @param taxes        how much of the price is GST
     * @param charge       what it cost to cancel, null unless it is cancelled
     * @param cancellation what it would cost now, null if it cannot be cancelled
     */
    public record BookingView(Long id, String type, String title, BigDecimal price, BigDecimal taxes,
            LocalDateTime startsAt, String status, String reference, BigDecimal charge, Quote cancellation) { }

    public record CheckoutView(Long id, Long tripId, String status, BigDecimal total, String currency,
            String gateway, String gatewayKey, String orderId, String failureReason, LocalDateTime expiresAt,
            LocalDateTime createdAt, BigDecimal refunded, List<BookingView> bookings) { }

    public record OfferView(Long id, String type, String provider, String title, BigDecimal price,
            LocalDateTime startsAt) { }

    /** What can be booked for a trip, and the current or last checkout if there is one. */
    public record BookingOverview(boolean demoBooking, List<OfferView> offers, BigDecimal total, String currency,
            boolean pricesExpired, CheckoutView checkout) { }

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);
    private static final int MINUTES_TO_PAY = 10;

    private final CheckoutRepository checkouts;
    private final BookingRepository bookings;
    private final TravelOfferRepository offers;
    private final ItineraryRepository itineraries;
    private final TripRepository trips;
    private final CurrentUser currentUser;
    private final PaymentGateway payments;
    private final BookingTerms terms;
    private final Outbox outbox;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final boolean demoBooking;

    public CheckoutService(CheckoutRepository checkouts, BookingRepository bookings,
            TravelOfferRepository offers, ItineraryRepository itineraries, TripRepository trips,
            CurrentUser currentUser, PaymentGateway payments, BookingTerms terms, Outbox outbox,
            TransactionTemplate transaction, Clock clock, @Value("${trippilot.demo-booking}") boolean demoBooking) {
        this.checkouts = checkouts;
        this.bookings = bookings;
        this.offers = offers;
        this.itineraries = itineraries;
        this.trips = trips;
        this.currentUser = currentUser;
        this.payments = payments;
        this.terms = terms;
        this.outbox = outbox;
        this.transaction = transaction;
        this.clock = clock;
        this.demoBooking = demoBooking;
    }

    @Transactional(readOnly = true)
    public BookingOverview overview(String email, Long tripId) {
        trips.findViewable(tripId, currentUser.require(email).getId())
                .orElseThrow(() -> new TripNotFoundException("Trip not found"));
        List<TravelOffer> bookable = currentOffers(tripId);
        return new BookingOverview(demoBooking,
                bookable.stream().map(offer -> new OfferView(offer.getId(), offer.getType().name(),
                        offer.getProvider(), offer.getTitle(), offer.getPrice(), offer.getStartsAt())).toList(),
                total(bookable), "INR", expired(bookable),
                checkouts.findFirstByTripIdOrderByIdDesc(tripId).map(this::view).orElse(null));
    }

    /** Only the owner pays. Repeating the request returns the same checkout. */
    public CheckoutView start(String email, Long tripId, String idempotencyKey) {
        if (!demoBooking) {
            throw new ConflictException("Demo booking is switched off. Book on the real websites instead.");
        }
        Long userId = currentUser.require(email).getId();
        Checkout checkout = transaction.execute(status -> findOrCreate(userId, tripId, idempotencyKey));
        if (checkout.getOrderId() == null) {
            // Outside the transaction, so a slow payment provider does not hold database locks.
            String orderId = payments.createOrder(checkout.getId(), checkout.getTotal(), checkout.getCurrency());
            checkout = transaction.execute(status -> {
                Checkout saved = checkouts.lock(checkoutId(userId, idempotencyKey, tripId)).orElseThrow();
                if (saved.getOrderId() == null) {
                    saved.setOrderId(orderId);
                }
                return saved;
            });
        }
        return view(checkout);
    }

    private Long checkoutId(Long userId, String key, Long tripId) {
        return checkouts.findByUserIdAndIdempotencyKey(userId, key)
                .or(() -> checkouts.findFirstByTripIdAndStatusIn(tripId, CheckoutStatus.ACTIVE))
                .orElseThrow().getId();
    }

    private Checkout findOrCreate(Long userId, Long tripId, String key) {
        trips.findOwned(tripId, userId).orElseThrow(() -> new TripNotFoundException("Trip not found"));
        Trip trip = trips.lock(tripId).orElseThrow();

        Optional<Checkout> repeated = checkouts.findByUserIdAndIdempotencyKey(userId, key);
        if (repeated.isPresent()) {
            if (!tripId.equals(repeated.get().getTripId())) {
                throw new ConflictException("This request was already used for another trip.");
            }
            return repeated.get();
        }

        List<TravelOffer> bookable = currentOffers(tripId);
        Optional<Checkout> active = checkouts.findFirstByTripIdAndStatusIn(tripId, CheckoutStatus.ACTIVE);
        if (active.isPresent()) {
            Checkout checkout = active.get();
            if (checkout.getStatus() != CheckoutStatus.PENDING_PAYMENT) {
                throw new ConflictException("This trip is already being booked.");
            }
            if (checkout.getExpiresAt().isAfter(now()) && sameOffers(checkout, bookable)) {
                return checkout;
            }
            checkout.moveTo(CheckoutStatus.EXPIRED);
            checkout.setNextRunAt(null);
        }

        if (bookable.isEmpty()) {
            throw new ConflictException("This trip has nothing to book.");
        }
        if (expired(bookable)) {
            throw new ConflictException("The prices have expired. Refresh them before you pay.");
        }

        Checkout checkout = new Checkout();
        checkout.setTripId(tripId);
        checkout.setTripTitle(trip.getTitle());
        checkout.setUserId(userId);
        checkout.setTotal(total(bookable));
        checkout.setCurrency("INR");
        checkout.setIdempotencyKey(key);
        checkout.setPaymentGateway(payments.name());
        checkout.setCreatedAt(now());
        checkout.setExpiresAt(now().plusMinutes(MINUTES_TO_PAY));
        checkout.setNextRunAt(checkout.getExpiresAt());
        Checkout saved = checkouts.save(checkout);
        bookable.forEach(offer -> bookings.save(new Booking(saved.getId(), offer)));
        trip.setStatus(Trip.BOOKING);
        return saved;
    }

    private boolean sameOffers(Checkout checkout, List<TravelOffer> bookable) {
        return bookingsOf(checkout).stream()
                .map(Booking::getTravelOfferId).toList()
                .equals(bookable.stream().map(TravelOffer::getId).toList());
    }

    /** Called by the browser after the payment window closes. */
    public CheckoutView confirmPayment(String email, Long checkoutId, String paymentId, String signature) {
        Checkout checkout = owned(email, checkoutId);
        BigDecimal paid = payments.verifyPayment(checkout.getOrderId(), paymentId, signature);
        paymentCaptured(checkout.getOrderId(), paymentId, paid);
        return view(checkouts.findById(checkoutId).orElseThrow());
    }

    /**
     * Called by both the browser and the payment provider's webhook, in any order and any number of
     * times. Only the first call has an effect.
     */
    public void paymentCaptured(String orderId, String paymentId, BigDecimal amount) {
        transaction.executeWithoutResult(status -> {
            Optional<Long> id = checkouts.findIdByOrderId(orderId);
            if (id.isEmpty()) {
                log.warn("Payment for unknown order {}", orderId);
                return;
            }
            Checkout checkout = checkouts.lock(id.get()).orElseThrow();
            if (checkout.getPaymentId() != null) {
                return;
            }
            if (amount.compareTo(checkout.getTotal()) != 0) {
                throw new PaymentRejectedException("The paid amount does not match the checkout.");
            }
            checkout.setPaymentId(paymentId);
            if (checkout.getStatus() == CheckoutStatus.EXPIRED) {
                checkout.setFailureReason("The payment arrived after the time to pay had ended.");
                checkout.moveTo(CheckoutStatus.COMPENSATING);
            } else {
                checkout.moveTo(CheckoutStatus.PAID);
            }
            checkout.setNextRunAt(now());
            if (checkout.getTripId() != null) {
                outbox.add(Outbox.BOOKING_TOPIC, "PaymentCaptured", checkout.getTripId(),
                        Map.of("amount", checkout.getTotal()));
            }
        });
    }

    /**
     * Cancels everything that is still booked, or stops an open payment.
     *
     * @param refund what the user was told to get back. It drops with time, so it may have changed since then.
     */
    @Transactional
    public CheckoutView cancel(String email, Long checkoutId, BigDecimal refund) {
        owned(email, checkoutId);
        Checkout checkout = checkouts.lock(checkoutId).orElseThrow();
        switch (checkout.getStatus()) {
            case CANCELLING, CANCELLED -> { }
            case PENDING_PAYMENT -> {
                checkout.moveTo(CheckoutStatus.EXPIRED);
                checkout.setNextRunAt(null);
                trips.findById(checkout.getTripId()).orElseThrow().setStatus(Trip.PLANNING);
            }
            case CONFIRMED -> cancel(checkout, bookingsOf(checkout).stream()
                    .filter(booking -> booking.getStatus() == Booking.Status.BOOKED).toList(), refund);
            default -> throw new ConflictException("This booking cannot be cancelled right now.");
        }
        return view(checkout);
    }

    /** Cancels one booking. The others stay. */
    @Transactional
    public CheckoutView cancelBooking(String email, Long checkoutId, Long bookingId, BigDecimal refund) {
        owned(email, checkoutId);
        Checkout checkout = checkouts.lock(checkoutId).orElseThrow();
        Booking booking = bookingsOf(checkout).stream().filter(one -> one.getId().equals(bookingId)).findFirst()
                .orElseThrow(() -> new TripNotFoundException("Booking not found"));
        switch (booking.getStatus()) {
            case CANCELLING, CANCELLED -> { }
            case BOOKED -> {
                if (checkout.getStatus() != CheckoutStatus.CONFIRMED) {
                    throw new ConflictException("Something else is being cancelled. Try again in a moment.");
                }
                cancel(checkout, List.of(booking), refund);
            }
            default -> throw new ConflictException("This booking cannot be cancelled right now.");
        }
        return view(checkout);
    }

    /** For the admin area: cancels all that is booked, without the charges that travellers pay. */
    @Transactional
    public void cancelWithoutCharge(Long checkoutId) {
        Checkout checkout = lockConfirmed(checkoutId, "Only a confirmed booking can be cancelled.",
                CheckoutStatus.CONFIRMED);
        bookingsOf(checkout).stream().filter(booking -> booking.getStatus() == Booking.Status.BOOKED)
                .forEach(booking -> booking.cancelFor(BigDecimal.ZERO));
        startCancelling(checkout);
    }

    /** For the admin area: gives money back although nothing, or nothing more, is cancelled. */
    @Transactional
    public void payBack(Long checkoutId, BigDecimal amount) {
        Checkout checkout = lockConfirmed(checkoutId, "Only a confirmed or cancelled booking can be paid back.",
                CheckoutStatus.CONFIRMED, CheckoutStatus.CANCELLED);
        if (amount.signum() <= 0 || amount.compareTo(canPayBack(checkout)) > 0) {
            throw new IllegalArgumentException("This is more than what is left of the payment.");
        }
        checkout.setGoodwill(checkout.getGoodwill().add(amount));
        checkout.setNextRunAt(now());
    }

    /** What is left of a payment after all refunds, also those that are on their way. */
    public BigDecimal canPayBack(Checkout checkout) {
        return switch (checkout.getStatus()) {
            case CONFIRMED, CANCELLED -> checkout.getTotal().subtract(
                    BookingProcess.owed(checkout, bookingsOf(checkout)));
            default -> BigDecimal.ZERO;
        };
    }

    private Checkout lockConfirmed(Long checkoutId, String otherwise, CheckoutStatus... allowed) {
        Checkout checkout = checkouts.lock(checkoutId)
                .orElseThrow(() -> new TripNotFoundException("Payment not found"));
        if (!List.of(allowed).contains(checkout.getStatus())) {
            throw new ConflictException(otherwise);
        }
        return checkout;
    }

    private void cancel(Checkout checkout, List<Booking> unwanted, BigDecimal expectedRefund) {
        List<Quote> quotes = unwanted.stream().map(booking -> terms.cancelling(checkout, booking)).toList();
        BigDecimal refund = quotes.stream().map(Quote::refund).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (expectedRefund == null || refund.compareTo(expectedRefund) != 0) {
            throw new ConflictException("What you get back has changed. Please look at it again.");
        }
        for (int i = 0; i < unwanted.size(); i++) {
            unwanted.get(i).cancelFor(quotes.get(i).charge());
        }
        startCancelling(checkout);
    }

    private void startCancelling(Checkout checkout) {
        checkout.moveTo(CheckoutStatus.CANCELLING);
        checkout.setNextRunAt(now());
        trips.findById(checkout.getTripId()).orElseThrow().setStatus(Trip.BOOKING);
    }

    private List<Booking> bookingsOf(Checkout checkout) {
        return bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(checkout.getId());
    }

    private Checkout owned(String email, Long checkoutId) {
        Long userId = currentUser.require(email).getId();
        return checkouts.findById(checkoutId)
                .filter(checkout -> checkout.getUserId().equals(userId))
                .orElseThrow(() -> new TripNotFoundException("Checkout not found"));
    }

    private List<TravelOffer> currentOffers(Long tripId) {
        return itineraries.findTopByTripIdOrderByVersionDesc(tripId).map(Itinerary::getId)
                .map(offers::findAllInItinerary).orElse(List.of());
    }

    /** Offers must still be valid when the time to pay runs out. */
    private boolean expired(List<TravelOffer> bookable) {
        LocalDateTime needed = now().plusMinutes(MINUTES_TO_PAY + 2);
        return bookable.stream().anyMatch(offer -> offer.getExpiresAt().isBefore(needed));
    }

    private static BigDecimal total(List<TravelOffer> bookable) {
        return bookable.stream().map(TravelOffer::getPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private CheckoutView view(Checkout checkout) {
        return new CheckoutView(checkout.getId(), checkout.getTripId(), checkout.getStatus().name(),
                checkout.getTotal(), checkout.getCurrency(), checkout.getPaymentGateway(), payments.publicKey(),
                checkout.getOrderId(), checkout.getFailureReason(), checkout.getExpiresAt(),
                checkout.getCreatedAt(), checkout.getRefundedAmount(),
                bookingsOf(checkout).stream().map(booking -> view(checkout, booking)).toList());
    }

    private BookingView view(Checkout checkout, Booking booking) {
        return new BookingView(booking.getId(), booking.getType().name(), booking.getTitle(), booking.getPrice(),
                terms.taxes(booking), booking.getStartsAt(), booking.getStatus().name(),
                booking.getProviderReference(), booking.getCancellationCharge(),
                checkout.getStatus() == CheckoutStatus.CONFIRMED && booking.getStatus() == Booking.Status.BOOKED
                        ? terms.cancelling(checkout, booking) : null);
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
