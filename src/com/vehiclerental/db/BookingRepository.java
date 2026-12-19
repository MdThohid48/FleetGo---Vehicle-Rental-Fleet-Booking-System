package com.vehiclerental.db;

import com.vehiclerental.exception.DatabaseException;
import com.vehiclerental.model.AvailabilityStatus;
import com.vehiclerental.model.Bike;
import com.vehiclerental.model.Booking;
import com.vehiclerental.model.BookingStatus;
import com.vehiclerental.model.Car;
import com.vehiclerental.model.CostBreakdown;
import com.vehiclerental.model.Customer;
import com.vehiclerental.model.ElectricScooter;
import com.vehiclerental.model.Insurable;
import com.vehiclerental.model.ThreeWheeler;
import com.vehiclerental.model.Vehicle;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC repository for Booking records with joined Vehicle and Customer hydration.
 */
public class BookingRepository {
    private final DatabaseManager dbManager;

    public BookingRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public Booking save(Booking booking) throws DatabaseException {
        String sql = """
            INSERT INTO bookings (
                vehicle_id, customer_id, rental_hours, base_rental_cost,
                insurance_cost, total_cost, insurance_included,
                insurance_details, pricing_notes, booking_status
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            CostBreakdown cb = booking.getCostBreakdown();
            ps.setInt(1, booking.getVehicle().getVehicleId());
            ps.setInt(2, booking.getCustomer().getCustomerId());
            ps.setInt(3, cb.getRentalHours());
            ps.setDouble(4, cb.getBaseRentalCost());
            ps.setDouble(5, cb.getInsuranceCost());
            ps.setDouble(6, cb.getTotalCost());
            ps.setInt(7, cb.isInsuranceIncluded() ? 1 : 0);
            ps.setString(8, cb.getInsuranceDetails());
            ps.setString(9, cb.getPricingNotes());
            ps.setString(10, booking.getStatus().name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    booking.setBookingId(keys.getInt(1));
                }
            }
            return findById(booking.getBookingId()).orElse(booking);
        } catch (SQLException e) {
            throw new DatabaseException("Failed to save booking record.", e);
        }
    }

    public List<Booking> findAll() throws DatabaseException {
        String sql = """
            SELECT b.*,
                   v.category, v.vehicle_name, v.brand, v.registration_number,
                   v.price_per_hour, v.availability_status, v.image_url,
                   v.extra_attr_1, v.extra_attr_2, v.extra_attr_3,
                   c.full_name, c.email, c.phone, c.license_number
            FROM bookings b
            JOIN vehicles v ON b.vehicle_id = v.vehicle_id
            JOIN customers c ON b.customer_id = c.customer_id
            ORDER BY b.booking_id DESC
        """;
        List<Booking> list = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapJoinedRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to fetch bookings.", e);
        }
    }

    public Optional<Booking> findById(int bookingId) throws DatabaseException {
        String sql = """
            SELECT b.*,
                   v.category, v.vehicle_name, v.brand, v.registration_number,
                   v.price_per_hour, v.availability_status, v.image_url,
                   v.extra_attr_1, v.extra_attr_2, v.extra_attr_3,
                   c.full_name, c.email, c.phone, c.license_number
            FROM bookings b
            JOIN vehicles v ON b.vehicle_id = v.vehicle_id
            JOIN customers c ON b.customer_id = c.customer_id
            WHERE b.booking_id = ?
        """;
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapJoinedRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to find booking ID: " + bookingId, e);
        }
    }

    public void updateStatus(int bookingId, BookingStatus status) throws DatabaseException {
        String sql = "UPDATE bookings SET booking_status = ? WHERE booking_id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, bookingId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to update booking status for ID: " + bookingId, e);
        }
    }

    public boolean hasActiveBookingsForVehicle(int vehicleId) throws DatabaseException {
        String sql = "SELECT COUNT(*) FROM bookings WHERE vehicle_id = ? AND booking_status = 'ACTIVE'";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, vehicleId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to check active bookings for vehicle ID: " + vehicleId, e);
        }
    }

    private Booking mapJoinedRow(ResultSet rs) throws SQLException {
        int vehicleId = rs.getInt("vehicle_id");
        String category = rs.getString("category");
        String name = rs.getString("vehicle_name");
        String brand = rs.getString("brand");
        String reg = rs.getString("registration_number");
        double price = rs.getDouble("price_per_hour");
        AvailabilityStatus avail = AvailabilityStatus.fromString(rs.getString("availability_status"));
        String imageUrl = rs.getString("image_url");
        String attr1 = rs.getString("extra_attr_1");
        String attr2 = rs.getString("extra_attr_2");
        String attr3 = rs.getString("extra_attr_3");

        Vehicle vehicle = switch (category.toUpperCase()) {
            case "CAR" -> new Car(vehicleId, name, brand, reg, price, avail, imageUrl,
                    attr1, Integer.parseInt(attr2), Double.parseDouble(attr3));
            case "BIKE" -> new Bike(vehicleId, name, brand, reg, price, avail, imageUrl,
                    Integer.parseInt(attr1), Boolean.parseBoolean(attr2));
            case "ELECTRIC_SCOOTER" -> new ElectricScooter(vehicleId, name, brand, reg, price, avail, imageUrl,
                    Integer.parseInt(attr1), Double.parseDouble(attr2));
            case "THREE_WHEELER" -> new ThreeWheeler(vehicleId, name, brand, reg, price, avail, imageUrl,
                    attr1 != null ? attr1 : "Electric",
                    attr2 != null ? Integer.parseInt(attr2) : 3);
            default -> throw new SQLException("Unknown category: " + category);
        };

        Customer customer = new Customer(
                rs.getInt("customer_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("license_number")
        );

        boolean insurable = vehicle instanceof Insurable;
        CostBreakdown cb = new CostBreakdown(
                rs.getInt("rental_hours"),
                rs.getDouble("base_rental_cost"),
                rs.getDouble("insurance_cost"),
                insurable,
                rs.getInt("insurance_included") == 1,
                rs.getString("insurance_details"),
                rs.getString("pricing_notes")
        );

        return new Booking(
                rs.getInt("booking_id"),
                vehicle,
                customer,
                cb,
                BookingStatus.fromString(rs.getString("booking_status")),
                rs.getString("created_at")
        );
    }
}
