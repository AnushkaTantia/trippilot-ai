package com.trippilot.common.exception;

/** The request is valid but does not fit the current state. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
