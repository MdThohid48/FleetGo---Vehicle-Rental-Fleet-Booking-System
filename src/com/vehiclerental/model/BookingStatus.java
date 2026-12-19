package com.vehiclerental.model;

/**
 * Represents the lifecycle status of a rental booking.
 */
public enum BookingStatus {
    ACTIVE,
    COMPLETED,
    CANCELLED;

    public static BookingStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Booking status cannot be null or blank.");
        }
        return BookingStatus.valueOf(value.trim().toUpperCase());
    }
}
