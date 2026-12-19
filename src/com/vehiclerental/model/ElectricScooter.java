package com.vehiclerental.model;

/**
 * ElectricScooter subclass demonstrating Inheritance and EV-discounted Polymorphism.
 * Intentionally does NOT implement Insurable so runtime interface checks are meaningfully demonstrated.
 */
public class ElectricScooter extends Vehicle {
    private int batteryRangeKm;
    private double evDiscountRate;

    public ElectricScooter(int vehicleId, String vehicleName, String brand, String registrationNumber,
                           double pricePerHour, AvailabilityStatus availabilityStatus, String imageUrl,
                           int batteryRangeKm, double evDiscountRate) {
        super(vehicleId, vehicleName, brand, registrationNumber, pricePerHour, availabilityStatus, imageUrl);
        setBatteryRangeKm(batteryRangeKm);
        setEvDiscountRate(evDiscountRate);
    }

    public int getBatteryRangeKm() {
        return batteryRangeKm;
    }

    public void setBatteryRangeKm(int batteryRangeKm) {
        if (batteryRangeKm < 10 || batteryRangeKm > 300) {
            throw new IllegalArgumentException("Battery range must be between 10 and 300 km.");
        }
        this.batteryRangeKm = batteryRangeKm;
    }

    public double getEvDiscountRate() {
        return evDiscountRate;
    }

    public void setEvDiscountRate(double evDiscountRate) {
        if (evDiscountRate < 0.0 || evDiscountRate > 0.50) {
            throw new IllegalArgumentException("EV discount rate must be between 0.0 and 0.50.");
        }
        this.evDiscountRate = evDiscountRate;
    }

    @Override
    public String getCategory() {
        return "ELECTRIC_SCOOTER";
    }

    @Override
    public double calculateRentalCost(int hours) {
        validateHours(hours);
        double gross = getPricePerHour() * hours;
        return roundCurrency(gross * (1.0 - evDiscountRate));
    }

    @Override
    public String displayDetails() {
        return super.displayDetails() + String.format(" | Range: %dkm | Eco EV Discount: %.0f%%",
                batteryRangeKm, evDiscountRate * 100);
    }
}
