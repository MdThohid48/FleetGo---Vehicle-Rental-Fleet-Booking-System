package com.vehiclerental.model;

/**
 * Car subclass demonstrating Inheritance, Polymorphism, and Insurable interface implementation.
 * Pricing rule: Base hourly rate + applicable hourly fuel surcharge.
 */
public class Car extends Vehicle implements Insurable {
    private static final double INSURANCE_RATE_PER_HOUR = 4.50;

    private String fuelType;
    private int seatingCapacity;
    private double fuelSurchargePerHour;

    public Car(int vehicleId, String vehicleName, String brand, String registrationNumber,
               double pricePerHour, AvailabilityStatus availabilityStatus, String imageUrl,
               String fuelType, int seatingCapacity, double fuelSurchargePerHour) {
        super(vehicleId, vehicleName, brand, registrationNumber, pricePerHour, availabilityStatus, imageUrl);
        setFuelType(fuelType);
        setSeatingCapacity(seatingCapacity);
        setFuelSurchargePerHour(fuelSurchargePerHour);
    }

    public String getFuelType() {
        return fuelType;
    }

    public void setFuelType(String fuelType) {
        if (fuelType == null || fuelType.isBlank()) {
            throw new IllegalArgumentException("Fuel type cannot be blank.");
        }
        this.fuelType = fuelType.trim();
    }

    public int getSeatingCapacity() {
        return seatingCapacity;
    }

    public void setSeatingCapacity(int seatingCapacity) {
        if (seatingCapacity < 2 || seatingCapacity > 9) {
            throw new IllegalArgumentException("Car seating capacity must be between 2 and 9.");
        }
        this.seatingCapacity = seatingCapacity;
    }

    public double getFuelSurchargePerHour() {
        return fuelSurchargePerHour;
    }

    public void setFuelSurchargePerHour(double fuelSurchargePerHour) {
        if (fuelSurchargePerHour < 0) {
            throw new IllegalArgumentException("Fuel surcharge cannot be negative.");
        }
        this.fuelSurchargePerHour = roundCurrency(fuelSurchargePerHour);
    }

    @Override
    public String getCategory() {
        return "CAR";
    }

    @Override
    public double calculateRentalCost(int hours) {
        validateHours(hours);
        double effectiveHourlyRate = getPricePerHour() + fuelSurchargePerHour;
        return roundCurrency(effectiveHourlyRate * hours);
    }

    @Override
    public double calculateInsurance(int hours) {
        validateHours(hours);
        return roundCurrency(INSURANCE_RATE_PER_HOUR * hours);
    }

    @Override
    public String getInsuranceDetails() {
        return String.format("Comprehensive Car Coverage ($%.2f/hr): Collision, Theft & Third-Party Liability",
                INSURANCE_RATE_PER_HOUR);
    }

    @Override
    public String displayDetails() {
        return super.displayDetails() + String.format(" | Fuel: %s (+$%.2f/hr) | Seats: %d",
                fuelType, fuelSurchargePerHour, seatingCapacity);
    }
}
