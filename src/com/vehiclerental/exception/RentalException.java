package com.vehiclerental.exception;

/**
 * Base exception for all domain and business-rule errors in the Vehicle Rental System.
 */
public class RentalException extends Exception {
    public RentalException(String message) {
        super(message);
    }

    public RentalException(String message, Throwable cause) {
        super(message, cause);
    }
}
