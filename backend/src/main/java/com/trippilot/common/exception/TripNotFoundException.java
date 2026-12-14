package com.trippilot.common.exception;

public class TripNotFoundException extends RuntimeException{
	
	public TripNotFoundException(String message) {
        super(message);
    }
}
