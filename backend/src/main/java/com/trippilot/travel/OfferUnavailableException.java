package com.trippilot.travel;

/** The provider answered, and the answer is no: sold out or expired. Retrying will not help. */
public class OfferUnavailableException extends RuntimeException {

    public OfferUnavailableException(String message) {
        super(message);
    }
}
