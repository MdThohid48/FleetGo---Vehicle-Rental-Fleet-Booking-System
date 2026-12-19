package com.vehiclerental.model;

/**
 * Represents the operational availability state of a fleet vehicle.
 */
public enum AvailabilityStatus {
    AVAILABLE,
    RENTED,
    MAINTENANCE;

    public static AvailabilityStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Availability status cannot be null or blank.");
        }
        return AvailabilityStatus.valueOf(value.trim().toUpperCase());
    }
}
