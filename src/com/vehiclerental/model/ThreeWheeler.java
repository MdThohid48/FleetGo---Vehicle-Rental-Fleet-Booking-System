package com.vehiclerental.model;

/**
 * ThreeWheeler subclass for compact urban three-wheeled passenger/utility vehicles.
 */
public class ThreeWheeler extends Vehicle implements Insurable {
    private static final double INSURANCE_RATE_PER_HOUR = 2.25;

    private String fuelType;
    private int passengerCapacity;

    public ThreeWheeler(int vehicleId, String vehicleName, String brand, String registrationNumber,
                        double pricePerHour, AvailabilityStatus availabilityStatus, String imageUrl,
                        String fuelType, int passengerCapacity) {
        super(vehicleId, vehicleName, brand, registrationNumber, pricePerHour, availabilityStatus, imageUrl);
        setFuelType(fuelType);
        setPassengerCapacity(passengerCapacity);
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

    public int getPassengerCapacity() {
        return passengerCapacity;
    }

    public void setPassengerCapacity(int passengerCapacity) {
        if (passengerCapacity < 1 || passengerCapacity > 6) {
            throw new IllegalArgumentException("Passenger capacity must be between 1 and 6.");
        }
        this.passengerCapacity = passengerCapacity;
    }

    @Override
    public String getCategory() {
        return "THREE_WHEELER";
    }

    @Override
    public double calculateRentalCost(int hours) {
        validateHours(hours);
        return roundCurrency(getPricePerHour() * hours);
    }

    @Override
    public double calculateInsurance(int hours) {
        validateHours(hours);
        return roundCurrency(INSURANCE_RATE_PER_HOUR * hours);
    }

    @Override
    public String getInsuranceDetails() {
        return String.format("Three-Wheeler Urban Coverage ($%.2f/hr): Passenger & Third-Party Liability",
                INSURANCE_RATE_PER_HOUR);
    }

    @Override
    public String displayDetails() {
        return super.displayDetails() + String.format(" | Fuel: %s | Capacity: %d passengers",
                fuelType, passengerCapacity);
    }
}
