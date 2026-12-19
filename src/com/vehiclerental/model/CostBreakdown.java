package com.vehiclerental.model;

/**
 * Immutable value object representing a dynamically calculated rental price breakdown.
 */
public class CostBreakdown {
    private final int rentalHours;
    private final double baseRentalCost;
    private final double insuranceCost;
    private final double totalCost;
    private final boolean insurable;
    private final boolean insuranceIncluded;
    private final String insuranceDetails;
    private final String pricingNotes;

    public CostBreakdown(int rentalHours, double baseRentalCost, double insuranceCost,
                         boolean insurable, boolean insuranceIncluded,
                         String insuranceDetails, String pricingNotes) {
        this.rentalHours = rentalHours;
        this.baseRentalCost = round(baseRentalCost);
        this.insuranceCost = round(insuranceCost);
        this.totalCost = round(this.baseRentalCost + this.insuranceCost);
        this.insurable = insurable;
        this.insuranceIncluded = insuranceIncluded;
        this.insuranceDetails = insuranceDetails;
        this.pricingNotes = pricingNotes;
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    public int getRentalHours() {
        return rentalHours;
    }

    public double getBaseRentalCost() {
        return baseRentalCost;
    }

    public double getInsuranceCost() {
        return insuranceCost;
    }

    public double getTotalCost() {
        return totalCost;
    }

    public boolean isInsurable() {
        return insurable;
    }

    public boolean isInsuranceIncluded() {
        return insuranceIncluded;
    }

    public String getInsuranceDetails() {
        return insuranceDetails;
    }

    public String getPricingNotes() {
        return pricingNotes;
    }
}
