package com.vehiclerental.model;

/**
 * Represents an authenticated account (USER or ADMIN) in the Auto Ultimate platform.
 */
public class User {
    private int userId;
    private String fullName;
    private String email;
    private String phone;
    private String licenseNumber;
    private String role; // USER or ADMIN
    private String passwordHash;
    private String createdAt;

    public User(int userId, String fullName, String email, String phone,
                String licenseNumber, String role, String passwordHash, String createdAt) {
        this.userId = userId;
        setFullName(fullName);
        setEmail(email);
        setPhone(phone);
        setLicenseNumber(licenseNumber);
        setRole(role);
        this.passwordHash = passwordHash;
        this.createdAt = createdAt;
    }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        this.fullName = fullName.trim();
    }

    public String getEmail() { return email; }
    public void setEmail(String email) {
        if (email == null || !email.contains("@") || !email.contains(".")) {
            throw new IllegalArgumentException("A valid email address is required.");
        }
        this.email = email.trim().toLowerCase();
    }

    public String getPhone() { return phone; }
    public void setPhone(String phone) {
        if (phone == null || phone.trim().length() < 7) {
            throw new IllegalArgumentException("Please enter a valid phone number.");
        }
        this.phone = phone.trim();
    }

    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = (licenseNumber == null || licenseNumber.isBlank())
                ? "N/A" : licenseNumber.trim().toUpperCase();
    }

    public String getRole() { return role; }
    public void setRole(String role) {
        String norm = (role == null || role.isBlank()) ? "USER" : role.trim().toUpperCase();
        if (!norm.equals("USER") && !norm.equals("ADMIN")) {
            throw new IllegalArgumentException("Role must be USER or ADMIN.");
        }
        this.role = norm;
    }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
