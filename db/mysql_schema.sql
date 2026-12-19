-- Fleet Go — MySQL 8.0 Database Schema
-- (Also auto-created on startup by DatabaseManager.java)

CREATE DATABASE IF NOT EXISTS fleet_go;
USE fleet_go;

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

CREATE TABLE IF NOT EXISTS customers (
    customer_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    phone VARCHAR(40) NOT NULL,
    license_number VARCHAR(60) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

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
