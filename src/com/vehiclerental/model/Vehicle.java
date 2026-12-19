package com.vehiclerental.model;

/**
 * Abstract base class representing any rentable vehicle in the fleet.
 * Demonstrates Abstraction, Encapsulation, Method Overloading, and Polymorphism.
 */
public abstract class Vehicle {
    private int vehicleId;
    private String vehicleName;
    private String brand;
    private String registrationNumber;
    private double pricePerHour;
    private AvailabilityStatus availabilityStatus;
    private String imageUrl;

    protected Vehicle() {
        this.availabilityStatus = AvailabilityStatus.AVAILABLE;
    }

    protected Vehicle(int vehicleId, String vehicleName, String brand, String registrationNumber,
                      double pricePerHour, AvailabilityStatus availabilityStatus, String imageUrl) {
        this.vehicleId = vehicleId;
        setVehicleName(vehicleName);
        setBrand(brand);
        setRegistrationNumber(registrationNumber);
        setPricePerHour(pricePerHour);
        setAvailabilityStatus(availabilityStatus == null ? AvailabilityStatus.AVAILABLE : availabilityStatus);
        setImageUrl(imageUrl);
    }

    public int getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(int vehicleId) {
        if (vehicleId < 0) {
            throw new IllegalArgumentException("Vehicle ID cannot be negative.");
        }
        this.vehicleId = vehicleId;
    }

    public String getVehicleName() {
        return vehicleName;
    }

    public void setVehicleName(String vehicleName) {
        if (vehicleName == null || vehicleName.isBlank()) {
            throw new IllegalArgumentException("Vehicle name cannot be blank.");
        }
        this.vehicleName = vehicleName.trim();
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        if (brand == null || brand.isBlank()) {
            throw new IllegalArgumentException("Brand cannot be blank.");
        }
        this.brand = brand.trim();
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        if (registrationNumber == null || registrationNumber.isBlank()) {
            throw new IllegalArgumentException("Registration number cannot be blank.");
        }
        this.registrationNumber = registrationNumber.trim().toUpperCase();
    }

    public double getPricePerHour() {
        return pricePerHour;
    }

    public void setPricePerHour(double pricePerHour) {
        if (pricePerHour <= 0) {
            throw new IllegalArgumentException("Price per hour must be greater than zero.");
        }
        this.pricePerHour = roundCurrency(pricePerHour);
    }

    public AvailabilityStatus getAvailabilityStatus() {
        return availabilityStatus;
    }

    public void setAvailabilityStatus(AvailabilityStatus availabilityStatus) {
        if (availabilityStatus == null) {
            throw new IllegalArgumentException("Availability status cannot be null.");
        }
        this.availabilityStatus = availabilityStatus;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = (imageUrl == null || imageUrl.isBlank()) ? "/assets/default-vehicle.svg" : imageUrl.trim();
    }

    public boolean isAvailable() {
        return this.availabilityStatus == AvailabilityStatus.AVAILABLE;
    }

    /**
     * Displays core vehicle details. Subclasses override to append category-specific specs.
     */
    public String displayDetails() {
        return String.format("[%s] %s %s (Reg: %s) | $%.2f/hr | Status: %s",
                getCategory(), brand, vehicleName, registrationNumber, pricePerHour, availabilityStatus);
    }

    /**
     * Abstract method implemented polymorphically by each vehicle subclass.
     */
    public abstract double calculateRentalCost(int hours);

    /**
     * Overloaded method demonstrating compile-time polymorphism (method overloading).
     * Applies a 10% long-duration discount when requested for bookings of 24 hours or more.
     */
    public double calculateRentalCost(int hours, boolean applyLongDurationDiscount) {
        double baseCost = calculateRentalCost(hours);
        if (applyLongDurationDiscount && hours >= 24) {
            return roundCurrency(baseCost * 0.90);
        }
        return roundCurrency(baseCost);
    }

    public abstract String getCategory();

    protected static void validateHours(int hours) {
        if (hours <= 0 || hours > 720) {
            throw new IllegalArgumentException("Rental hours must be between 1 and 720.");
        }
    }

    protected static double roundCurrency(double amount) {
        return Math.round(amount * 100.0) / 100.0;
    }

    @Override
    public String toString() {
        return displayDetails();
    }
}
