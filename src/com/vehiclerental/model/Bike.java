package com.vehiclerental.model;

/**
 * Bike subclass demonstrating Inheritance, Polymorphism, and Insurable interface implementation.
 * Pricing rule: Affordable hourly rental rate.
 */
public class Bike extends Vehicle implements Insurable {
    private static final double INSURANCE_RATE_PER_HOUR = 1.75;

    private int engineCC;
    private boolean helmetIncluded;

    public Bike(int vehicleId, String vehicleName, String brand, String registrationNumber,
                double pricePerHour, AvailabilityStatus availabilityStatus, String imageUrl,
                int engineCC, boolean helmetIncluded) {
        super(vehicleId, vehicleName, brand, registrationNumber, pricePerHour, availabilityStatus, imageUrl);
        setEngineCC(engineCC);
        this.helmetIncluded = helmetIncluded;
    }

    public int getEngineCC() {
        return engineCC;
    }

    public void setEngineCC(int engineCC) {
        if (engineCC < 50 || engineCC > 2500) {
            throw new IllegalArgumentException("Engine CC must be between 50 and 2500.");
        }
        this.engineCC = engineCC;
    }

    public boolean isHelmetIncluded() {
        return helmetIncluded;
    }

    public void setHelmetIncluded(boolean helmetIncluded) {
        this.helmetIncluded = helmetIncluded;
    }

    @Override
    public String getCategory() {
        return "BIKE";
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
        return String.format("Rider & Bike Protection ($%.2f/hr): Accident Medical & Theft Coverage",
                INSURANCE_RATE_PER_HOUR);
    }

    @Override
    public String displayDetails() {
        return super.displayDetails() + String.format(" | Engine: %dcc | Helmet Included: %s",
                engineCC, helmetIncluded ? "Yes" : "No");
    }
}
