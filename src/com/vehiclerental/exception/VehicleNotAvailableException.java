package com.vehiclerental.exception;

/**
 * Thrown when a customer attempts to book a vehicle that is not currently AVAILABLE.
 */
public class VehicleNotAvailableException extends RentalException {
    public VehicleNotAvailableException(String message) {
        super(message);
    }
}
