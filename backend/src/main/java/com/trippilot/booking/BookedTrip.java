package com.trippilot.booking;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.trippilot.travel.BookingGateway;

/** Lets the trip manager look at and change confirmed bookings without knowing how booking works. */
@Component
public class BookedTrip {

    private final CheckoutRepository checkouts;
    private final BookingRepository bookings;
    private final BookingGateway providers;

    BookedTrip(CheckoutRepository checkouts, BookingRepository bookings, BookingGateway providers) {
        this.checkouts = checkouts;
        this.bookings = bookings;
        this.providers = providers;
    }

    /** Empty unless the booking exists and its trip is still booked. */
    public Optional<Long> tripOf(String providerReference) {
        return bookings.findByProviderReference(providerReference)
                .flatMap(booking -> checkouts.findById(booking.getCheckoutId()))
                .filter(checkout -> checkout.getStatus() == CheckoutStatus.CONFIRMED)
                .map(Checkout::getTripId);
    }

    /** Everything booked together with this booking. */
    public List<Booking> bookedWith(String providerReference) {
        Booking booking = bookings.findByProviderReference(providerReference).orElseThrow();
        return bookings.findAllByCheckoutIdOrderByStartsAtAscIdAsc(booking.getCheckoutId()).stream()
                .filter(other -> other.getStatus() == Booking.Status.BOOKED).toList();
    }

    /** Both calls to the provider are safe to repeat, so a failure half-way can simply be retried. */
    @Transactional
    public void move(Long bookingId, LocalDateTime startsAt) {
        Booking booking = bookings.findById(bookingId).orElseThrow();
        providers.reschedule(booking.getProviderReference(), startsAt);
        booking.setStartsAt(startsAt);
    }

    @Transactional
    public void cancel(Long bookingId) {
        Booking booking = bookings.findById(bookingId).orElseThrow();
        providers.cancel(booking.idempotencyKey());
        booking.setStatus(Booking.Status.CANCELLED);
    }
}
