package com.trippilot.destination.provider;

public class GeoapifyProviderException extends RuntimeException {
	
	public GeoapifyProviderException(String message) {
        super(message);
    }

    public GeoapifyProviderException(String message, Throwable cause) {
        super(message, cause);
    }
}
