package com.vehiclerental.db;

import com.vehiclerental.exception.DatabaseException;
import com.vehiclerental.model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC repository for Customer records.
 */
public class CustomerRepository {
    private final DatabaseManager dbManager;

    public CustomerRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public Customer findOrCreate(Customer customer) throws DatabaseException {
        String findSql = "SELECT * FROM customers WHERE email = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement findPs = conn.prepareStatement(findSql)) {
            findPs.setString(1, customer.getEmail());
            try (ResultSet rs = findPs.executeQuery()) {
                if (rs.next()) {
                    int existingId = rs.getInt("customer_id");
                    String updateSql = "UPDATE customers SET full_name = ?, phone = ?, license_number = ? WHERE customer_id = ?";
                    try (PreparedStatement updPs = conn.prepareStatement(updateSql)) {
                        updPs.setString(1, customer.getFullName());
                        updPs.setString(2, customer.getPhone());
                        updPs.setString(3, customer.getLicenseNumber());
                        updPs.setInt(4, existingId);
                        updPs.executeUpdate();
                    }
                    customer.setCustomerId(existingId);
                    return customer;
                }
            }

            String insertSql = "INSERT INTO customers (full_name, email, phone, license_number) VALUES (?, ?, ?, ?)";
            try (PreparedStatement insPs = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                insPs.setString(1, customer.getFullName());
                insPs.setString(2, customer.getEmail());
                insPs.setString(3, customer.getPhone());
                insPs.setString(4, customer.getLicenseNumber());
                insPs.executeUpdate();
                try (ResultSet keys = insPs.getGeneratedKeys()) {
                    if (keys.next()) {
                        customer.setCustomerId(keys.getInt(1));
                    }
                }
            }
            return customer;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to persist customer record.", e);
        }
    }

    public Optional<Customer> findById(int customerId) throws DatabaseException {
        String sql = "SELECT * FROM customers WHERE customer_id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to find customer ID: " + customerId, e);
        }
    }

    public List<Customer> findAll() throws DatabaseException {
        String sql = "SELECT * FROM customers ORDER BY customer_id DESC";
        List<Customer> list = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to fetch customers.", e);
        }
    }

    public static Customer mapRow(ResultSet rs) throws SQLException {
        return new Customer(
                rs.getInt("customer_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("license_number")
        );
    }
}
