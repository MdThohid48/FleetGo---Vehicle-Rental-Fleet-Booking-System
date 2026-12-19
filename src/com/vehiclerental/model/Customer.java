package com.vehiclerental.model;

/**
 * Encapsulates customer profile details with input validation.
 */
public class Customer {
    private int customerId;
    private String fullName;
    private String email;
    private String phone;
    private String licenseNumber;

    public Customer(int customerId, String fullName, String email, String phone, String licenseNumber) {
        this.customerId = customerId;
        setFullName(fullName);
        setEmail(email);
        setPhone(phone);
        setLicenseNumber(licenseNumber);
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Customer full name cannot be blank.");
        }
        this.fullName = fullName.trim();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        if (email == null || !email.contains("@") || !email.contains(".")) {
            throw new IllegalArgumentException("A valid email address is required.");
        }
        this.email = email.trim().toLowerCase();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        if (phone == null || phone.trim().length() < 7) {
            throw new IllegalArgumentException("A valid phone number (at least 7 characters) is required.");
        }
        this.phone = phone.trim();
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = (licenseNumber == null || licenseNumber.isBlank())
                ? "N/A"
                : licenseNumber.trim().toUpperCase();
    }
}
