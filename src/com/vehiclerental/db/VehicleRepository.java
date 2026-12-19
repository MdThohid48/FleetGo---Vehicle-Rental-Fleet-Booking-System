package com.vehiclerental.db;

import com.vehiclerental.exception.DatabaseException;
import com.vehiclerental.model.AvailabilityStatus;
import com.vehiclerental.model.Bike;
import com.vehiclerental.model.Car;
import com.vehiclerental.model.ElectricScooter;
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
 * JDBC repository for Vehicle entities, instantiating Car, Bike, or ElectricScooter polymorphically.
 */
public class VehicleRepository {
    private final DatabaseManager dbManager;

    public VehicleRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public List<Vehicle> findAll() throws DatabaseException {
        String sql = "SELECT * FROM vehicles ORDER BY vehicle_id ASC";
        List<Vehicle> list = new ArrayList<>();
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to fetch vehicles.", e);
        }
    }

    public Optional<Vehicle> findById(int vehicleId) throws DatabaseException {
        String sql = "SELECT * FROM vehicles WHERE vehicle_id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, vehicleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to find vehicle by ID: " + vehicleId, e);
        }
    }

    public Vehicle save(Vehicle vehicle) throws DatabaseException {
        String sql = """
            INSERT INTO vehicles (
                category, vehicle_name, brand, registration_number,
                price_per_hour, availability_status, image_url,
                extra_attr_1, extra_attr_2, extra_attr_3
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindVehicleParams(ps, vehicle);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    vehicle.setVehicleId(keys.getInt(1));
                }
            }
            return vehicle;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to save vehicle (registration numbers must be unique).", e);
        }
    }

    public void update(Vehicle vehicle) throws DatabaseException {
        String sql = """
            UPDATE vehicles SET
                category = ?, vehicle_name = ?, brand = ?, registration_number = ?,
                price_per_hour = ?, availability_status = ?, image_url = ?,
                extra_attr_1 = ?, extra_attr_2 = ?, extra_attr_3 = ?
            WHERE vehicle_id = ?
        """;
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindVehicleParams(ps, vehicle);
            ps.setInt(11, vehicle.getVehicleId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to update vehicle ID: " + vehicle.getVehicleId(), e);
        }
    }

    public void updateAvailability(int vehicleId, AvailabilityStatus status) throws DatabaseException {
        String sql = "UPDATE vehicles SET availability_status = ? WHERE vehicle_id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setInt(2, vehicleId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to update availability for vehicle ID: " + vehicleId, e);
        }
    }

    public void delete(int vehicleId) throws DatabaseException {
        String sql = "DELETE FROM vehicles WHERE vehicle_id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, vehicleId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to delete vehicle ID: " + vehicleId, e);
        }
    }

    private void bindVehicleParams(PreparedStatement ps, Vehicle vehicle) throws SQLException {
        ps.setString(1, vehicle.getCategory());
        ps.setString(2, vehicle.getVehicleName());
        ps.setString(3, vehicle.getBrand());
        ps.setString(4, vehicle.getRegistrationNumber());
        ps.setDouble(5, vehicle.getPricePerHour());
        ps.setString(6, vehicle.getAvailabilityStatus().name());
        ps.setString(7, vehicle.getImageUrl());

        if (vehicle instanceof Car car) {
            ps.setString(8, car.getFuelType());
            ps.setString(9, String.valueOf(car.getSeatingCapacity()));
            ps.setString(10, String.valueOf(car.getFuelSurchargePerHour()));
        } else if (vehicle instanceof Bike bike) {
            ps.setString(8, String.valueOf(bike.getEngineCC()));
            ps.setString(9, String.valueOf(bike.isHelmetIncluded()));
            ps.setString(10, null);
        } else if (vehicle instanceof ElectricScooter scooter) {
            ps.setString(8, String.valueOf(scooter.getBatteryRangeKm()));
            ps.setString(9, String.valueOf(scooter.getEvDiscountRate()));
            ps.setString(10, null);
        } else if (vehicle instanceof ThreeWheeler tw) {
            ps.setString(8, tw.getFuelType());
            ps.setString(9, String.valueOf(tw.getPassengerCapacity()));
            ps.setString(10, null);
        } else {
            ps.setString(8, null);
            ps.setString(9, null);
            ps.setString(10, null);
        }
    }

    public static Vehicle mapRow(ResultSet rs) throws SQLException {
        int id = rs.getInt("vehicle_id");
        String category = rs.getString("category");
        String name = rs.getString("vehicle_name");
        String brand = rs.getString("brand");
        String reg = rs.getString("registration_number");
        double price = rs.getDouble("price_per_hour");
        AvailabilityStatus status = AvailabilityStatus.fromString(rs.getString("availability_status"));
        String imageUrl = rs.getString("image_url");
        String attr1 = rs.getString("extra_attr_1");
        String attr2 = rs.getString("extra_attr_2");
        String attr3 = rs.getString("extra_attr_3");

        return switch (category.toUpperCase()) {
            case "CAR" -> new Car(
                    id, name, brand, reg, price, status, imageUrl,
                    attr1 != null ? attr1 : "Petrol",
                    attr2 != null ? Integer.parseInt(attr2) : 5,
                    attr3 != null ? Double.parseDouble(attr3) : 2.50
            );
            case "BIKE" -> new Bike(
                    id, name, brand, reg, price, status, imageUrl,
                    attr1 != null ? Integer.parseInt(attr1) : 150,
                    attr2 != null && Boolean.parseBoolean(attr2)
            );
            case "ELECTRIC_SCOOTER" -> new ElectricScooter(
                    id, name, brand, reg, price, status, imageUrl,
                    attr1 != null ? Integer.parseInt(attr1) : 100,
                    attr2 != null ? Double.parseDouble(attr2) : 0.15
            );
            case "THREE_WHEELER" -> new ThreeWheeler(
                    id, name, brand, reg, price, status, imageUrl,
                    attr1 != null ? attr1 : "Electric",
                    attr2 != null ? Integer.parseInt(attr2) : 3
            );
            default -> throw new SQLException("Unknown vehicle category in database: " + category);
        };
    }
}
