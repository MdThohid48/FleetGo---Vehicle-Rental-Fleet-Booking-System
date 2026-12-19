package com.vehiclerental.model;

/**
 * Defines insurance calculation and policy metadata for insurable vehicle categories.
 */
public interface Insurable {
    double calculateInsurance(int hours);

    String getInsuranceDetails();
}
