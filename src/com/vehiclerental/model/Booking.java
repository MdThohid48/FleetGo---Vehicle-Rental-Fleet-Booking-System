package com.vehiclerental.model;

/**
 * Booking entity demonstrating Composition:
 * A Booking HAS-A Vehicle, HAS-A Customer, and HAS-A CostBreakdown.
 */
public class Booking {
    private int bookingId;
    private Vehicle vehicle;
    private Customer customer;
    private CostBreakdown costBreakdown;
    private BookingStatus status;
    private String createdAt;

    public Booking(int bookingId, Vehicle vehicle, Customer customer,
                   CostBreakdown costBreakdown, BookingStatus status, String createdAt) {
        if (vehicle == null) {
            throw new IllegalArgumentException("Booking requires a valid vehicle.");
        }
        if (customer == null) {
            throw new IllegalArgumentException("Booking requires a valid customer.");
        }
        if (costBreakdown == null) {
            throw new IllegalArgumentException("Booking requires a cost breakdown.");
        }
        this.bookingId = bookingId;
        this.vehicle = vehicle;
        this.customer = customer;
        this.costBreakdown = costBreakdown;
        this.status = status == null ? BookingStatus.ACTIVE : status;
        this.createdAt = createdAt;
    }

    public int getBookingId() {
        return bookingId;
    }

    public void setBookingId(int bookingId) {
        this.bookingId = bookingId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Customer getCustomer() {
        return customer;
    }

    public CostBreakdown getCostBreakdown() {
        return costBreakdown;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Booking status cannot be null.");
        }
        this.status = status;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
