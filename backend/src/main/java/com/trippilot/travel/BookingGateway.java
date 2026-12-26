package com.trippilot.travel;

import java.time.LocalDateTime;

/** Books, moves and cancels offers with the company that sells them. Every call is safe to repeat. */
public interface BookingGateway {

    /** The same key never creates a second booking. Returns the provider's reference. */
    String book(String offerId, String idempotencyKey);

    /** Cancels whatever was booked with this key, if anything, even if the reply to book() was lost. */
    void cancel(String idempotencyKey);

    void reschedule(String reference, LocalDateTime startsAt);
}
