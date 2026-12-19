package com.vehiclerental.exception;

/**
 * Thrown when rental hours are zero, negative, or exceed allowed limits.
 */
public class InvalidRentalDurationException extends RentalException {
    public InvalidRentalDurationException(String message) {
        super(message);
    }
}
