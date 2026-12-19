package com.vehiclerental.db;

import com.vehiclerental.exception.DatabaseException;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * Manages MySQL (primary) and SQLite (test) JDBC connections, schema initialization, and fleet seeding.
 */
public class DatabaseManager {
    private final String jdbcUrl;
    private final String dbUser;
    private final String dbPassword;
    private final boolean isMySql;

    /**
     * Loads MySQL configuration from db.properties (and optional environment variables).
     */
    public DatabaseManager() {
        Properties props = new Properties();
        File cfg = new File("db.properties");
        if (cfg.exists()) {
            try (FileInputStream fis = new FileInputStream(cfg)) {
                props.load(fis);
            } catch (IOException ignored) {
            }
        }

        String dbType = envOrProp("DB_TYPE", props, "db.type", "mysql");
        if ("sqlite".equalsIgnoreCase(dbType)) {
            String sqlitePath = envOrProp("SQLITE_PATH", props, "sqlite.path", "data/rental_fleet.db");
            ensureParentDir(sqlitePath);
            this.jdbcUrl = "jdbc:sqlite:" + sqlitePath;
            this.dbUser = null;
            this.dbPassword = null;
            this.isMySql = false;
        } else {
            String host = envOrProp("MYSQL_HOST", props, "mysql.host", "localhost");
            String port = envOrProp("MYSQL_PORT", props, "mysql.port", "3306");
            String database = envOrProp("MYSQL_DB", props, "mysql.database", "fleet_go");
            this.dbUser = envOrProp("MYSQL_USER", props, "mysql.user", "root");
            this.dbPassword = envOrProp("MYSQL_PASSWORD", props, "mysql.password", "");
            this.jdbcUrl = String.format(
                    "jdbc:mysql://%s:%s/%s?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                    host, port, database
            );
            this.isMySql = true;
        }
    }

    /**
     * Explicit SQLite constructor for isolated unit/integration tests.
     */
    public DatabaseManager(String sqliteFilePath) {
        ensureParentDir(sqliteFilePath);
        this.jdbcUrl = "jdbc:sqlite:" + sqliteFilePath;
        this.dbUser = null;
        this.dbPassword = null;
        this.isMySql = false;
    }

    private static void ensureParentDir(String filePath) {
        File dbFile = new File(filePath);
        File parent = dbFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
    }

    private static String envOrProp(String envKey, Properties props, String propKey, String defaultVal) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String propVal = props.getProperty(propKey);
        return propVal != null ? propVal.trim() : defaultVal;
    }

    public boolean isMySql() {
        return isMySql;
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public Connection getConnection() throws SQLException {
        if (isMySql) {
            return DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
        }
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    public void initializeDatabase() throws DatabaseException {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            if (isMySql) {
                initMySqlSchema(stmt);
            } else {
                initSqliteSchema(stmt);
            }
            seedInitialDataIfEmpty(conn);
        } catch (SQLException e) {
            throw new DatabaseException("Failed to initialize database schema (" + jdbcUrl + "): " + e.getMessage(), e);
        }
    }

    private void initMySqlSchema(Statement stmt) throws SQLException {
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS vehicles (
                vehicle_id INT AUTO_INCREMENT PRIMARY KEY,
                category VARCHAR(32) NOT NULL,
                vehicle_name VARCHAR(100) NOT NULL,
                brand VARCHAR(80) NOT NULL,
                registration_number VARCHAR(40) NOT NULL UNIQUE,
                price_per_hour DOUBLE NOT NULL,
                availability_status VARCHAR(24) NOT NULL,
                image_url VARCHAR(255) NOT NULL,
                extra_attr_1 VARCHAR(100),
                extra_attr_2 VARCHAR(100),
                extra_attr_3 VARCHAR(100)
            ) ENGINE=InnoDB;
        """);

        stmt.execute("""
            CREATE TABLE IF NOT EXISTS customers (
                customer_id INT AUTO_INCREMENT PRIMARY KEY,
                full_name VARCHAR(120) NOT NULL,
                email VARCHAR(160) NOT NULL UNIQUE,
                phone VARCHAR(40) NOT NULL,
                license_number VARCHAR(60) NOT NULL,
                created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
            ) ENGINE=InnoDB;
        """);

        stmt.execute("""
            CREATE TABLE IF NOT EXISTS bookings (
                booking_id INT AUTO_INCREMENT PRIMARY KEY,
                vehicle_id INT NOT NULL,
                customer_id INT NOT NULL,
                rental_hours INT NOT NULL,
                base_rental_cost DOUBLE NOT NULL,
                insurance_cost DOUBLE NOT NULL,
                total_cost DOUBLE NOT NULL,
                insurance_included TINYINT(1) NOT NULL,
                insurance_details VARCHAR(255) NOT NULL,
                pricing_notes VARCHAR(255) NOT NULL,
                booking_status VARCHAR(24) NOT NULL,
                created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                FOREIGN KEY (vehicle_id) REFERENCES vehicles(vehicle_id) ON DELETE CASCADE,
                FOREIGN KEY (customer_id) REFERENCES customers(customer_id) ON DELETE CASCADE
            ) ENGINE=InnoDB;
        """);

        stmt.execute("""
            CREATE TABLE IF NOT EXISTS users (
                user_id INT AUTO_INCREMENT PRIMARY KEY,
                full_name VARCHAR(120) NOT NULL,
                email VARCHAR(160) NOT NULL UNIQUE,
                phone VARCHAR(40) NOT NULL,
                license_number VARCHAR(60) NOT NULL,
                role VARCHAR(20) NOT NULL DEFAULT 'USER',
                password_hash VARCHAR(255) NOT NULL,
                created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
            ) ENGINE=InnoDB;
        """);
    }

    private void initSqliteSchema(Statement stmt) throws SQLException {
        stmt.execute("""
            CREATE TABLE IF NOT EXISTS vehicles (
                vehicle_id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                vehicle_name TEXT NOT NULL,
                brand TEXT NOT NULL,
                registration_number TEXT NOT NULL UNIQUE,
                price_per_hour REAL NOT NULL,
                availability_status TEXT NOT NULL,
                image_url TEXT NOT NULL,
                extra_attr_1 TEXT,
                extra_attr_2 TEXT,
                extra_attr_3 TEXT
            );
        """);

        stmt.execute("""
            CREATE TABLE IF NOT EXISTS customers (
                customer_id INTEGER PRIMARY KEY AUTOINCREMENT,
                full_name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                phone TEXT NOT NULL,
                license_number TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT (datetime('now'))
            );
        """);

        stmt.execute("""
            CREATE TABLE IF NOT EXISTS bookings (
                booking_id INTEGER PRIMARY KEY AUTOINCREMENT,
                vehicle_id INTEGER NOT NULL,
                customer_id INTEGER NOT NULL,
                rental_hours INTEGER NOT NULL,
                base_rental_cost REAL NOT NULL,
                insurance_cost REAL NOT NULL,
                total_cost REAL NOT NULL,
                insurance_included INTEGER NOT NULL,
                insurance_details TEXT NOT NULL,
                pricing_notes TEXT NOT NULL,
                booking_status TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT (datetime('now')),
                FOREIGN KEY (vehicle_id) REFERENCES vehicles(vehicle_id) ON DELETE CASCADE,
                FOREIGN KEY (customer_id) REFERENCES customers(customer_id) ON DELETE CASCADE
            );
        """);

        stmt.execute("""
            CREATE TABLE IF NOT EXISTS users (
                user_id INTEGER PRIMARY KEY AUTOINCREMENT,
                full_name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                phone TEXT NOT NULL,
                license_number TEXT NOT NULL,
                role TEXT NOT NULL DEFAULT 'USER',
                password_hash TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT (datetime('now'))
            );
        """);
    }

    private void seedInitialDataIfEmpty(Connection conn) throws SQLException {
        try (Statement check = conn.createStatement();
             ResultSet rs = check.executeQuery("SELECT COUNT(*) FROM vehicles")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }

        String insertVehicle = """
            INSERT INTO vehicles (
                category, vehicle_name, brand, registration_number,
                price_per_hour, availability_status, image_url,
                extra_attr_1, extra_attr_2, extra_attr_3
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

        Object[][] seedVehicles = {
            {"CAR", "Camry Hybrid", "Toyota", "KA-01-MX-4021", 18.00, "AVAILABLE", "/assets/car-sedan.png", "Hybrid", "5", "2.50"},
            {"CAR", "Civic RS", "Honda", "KA-05-AB-8812", 16.50, "AVAILABLE", "/assets/car-sedan.png", "Petrol", "5", "3.20"},
            {"CAR", "Model 3", "Tesla", "KA-03-EV-9001", 24.00, "AVAILABLE", "/assets/car-ev.png", "Electric", "5", "0.75"},
            {"CAR", "Creta SX", "Hyundai", "KA-02-CD-3319", 15.00, "MAINTENANCE", "/assets/car-suv.png", "Diesel", "5", "3.00"},

            {"BIKE", "MT-15 V2", "Yamaha", "KA-01-BK-2104", 7.50, "AVAILABLE", "/assets/bike-sport.png", "155", "true", null},
            {"BIKE", "Classic 350", "Royal Enfield", "KA-04-RE-7741", 9.00, "AVAILABLE", "/assets/bike-cruiser.png", "349", "true", null},
            {"BIKE", "Duke 250", "KTM", "KA-01-KT-5510", 8.50, "AVAILABLE", "/assets/bike-sport.png", "248", "false", null},

            {"ELECTRIC_SCOOTER", "450X Pro", "Ather", "KA-01-ES-1102", 5.00, "AVAILABLE", "/assets/scooter-ev.png", "110", "0.15", null},
            {"ELECTRIC_SCOOTER", "S1 Pro", "Ola Electric", "KA-03-ES-2240", 4.50, "AVAILABLE", "/assets/scooter-ev.png", "135", "0.20", null},
            {"ELECTRIC_SCOOTER", "iQube ST", "TVS", "KA-05-ES-3398", 4.25, "AVAILABLE", "/assets/scooter-ev.png", "100", "0.10", null},

            {"THREE_WHEELER", "Treo Zor EV", "Mahindra", "KA-01-TW-7104", 6.50, "AVAILABLE", "/assets/scooter-ev.png", "Electric", "3", null},
            {"THREE_WHEELER", "RE Compact", "Bajaj", "KA-02-TW-8820", 6.00, "AVAILABLE", "/assets/scooter-ev.png", "CNG", "3", null}
        };

        try (PreparedStatement ps = conn.prepareStatement(insertVehicle)) {
            for (Object[] row : seedVehicles) {
                ps.setString(1, (String) row[0]);
                ps.setString(2, (String) row[1]);
                ps.setString(3, (String) row[2]);
                ps.setString(4, (String) row[3]);
                ps.setDouble(5, (Double) row[4]);
                ps.setString(6, (String) row[5]);
                ps.setString(7, (String) row[6]);
                ps.setString(8, (String) row[7]);
                ps.setString(9, (String) row[8]);
                ps.setString(10, (String) row[9]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
