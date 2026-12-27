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

    public record BookingView(Long id, String type, String title, BigDecimal price, LocalDateTime startsAt,
            String status, String reference) { }

    public record CheckoutView(Long id, Long tripId, String status, BigDecimal total, String currency,
            String gateway, String gatewayKey, String orderId, String failureReason, LocalDateTime expiresAt,
            boolean refunded, List<BookingView> bookings) { }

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
    private final Outbox outbox;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final boolean demoBooking;

    public CheckoutService(CheckoutRepository checkouts, BookingRepository bookings,
            TravelOfferRepository offers, ItineraryRepository itineraries, TripRepository trips,
            CurrentUser currentUser, PaymentGateway payments, Outbox outbox, TransactionTemplate transaction,
            Clock clock, @Value("${trippilot.demo-booking}") boolean demoBooking) {
        this.checkouts = checkouts;
        this.bookings = bookings;
        this.offers = offers;
        this.itineraries = itineraries;
        this.trips = trips;
        this.currentUser = currentUser;
        this.payments = payments;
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
        checkout.setExpiresAt(now().plusMinutes(MINUTES_TO_PAY));
        checkout.setNextRunAt(checkout.getExpiresAt());
        Checkout saved = checkouts.save(checkout);
        bookable.forEach(offer -> bookings.save(new Booking(saved.getId(), offer)));
        trip.setStatus(Trip.BOOKING);
        return saved;
    }

    private boolean sameOffers(Checkout checkout, List<TravelOffer> bookable) {
        return bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(checkout.getId()).stream()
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

    @Transactional
    public CheckoutView cancel(String email, Long checkoutId) {
        owned(email, checkoutId);
        Checkout checkout = checkouts.lock(checkoutId).orElseThrow();
        switch (checkout.getStatus()) {
            case CANCELLING, CANCELLED -> { }
            case PENDING_PAYMENT -> {
                checkout.moveTo(CheckoutStatus.EXPIRED);
                checkout.setNextRunAt(null);
                trips.findById(checkout.getTripId()).orElseThrow().setStatus(Trip.PLANNING);
            }
            case CONFIRMED -> {
                checkout.moveTo(CheckoutStatus.CANCELLING);
                checkout.setNextRunAt(now());
                trips.findById(checkout.getTripId()).orElseThrow().setStatus(Trip.BOOKING);
            }
            default -> throw new ConflictException("This booking cannot be cancelled right now.");
        }
        return view(checkout);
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
                checkout.getRefundId() != null,
                bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(checkout.getId()).stream()
                        .map(booking -> new BookingView(booking.getId(), booking.getType().name(),
                                booking.getTitle(), booking.getPrice(), booking.getStartsAt(),
                                booking.getStatus().name(), booking.getProviderReference())).toList());
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
