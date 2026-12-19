package com.vehiclerental;

import com.vehiclerental.db.BookingRepository;
import com.vehiclerental.db.CustomerRepository;
import com.vehiclerental.db.DatabaseManager;
import com.vehiclerental.db.VehicleRepository;
import com.vehiclerental.exception.InvalidRentalDurationException;
import com.vehiclerental.exception.VehicleNotAvailableException;
import com.vehiclerental.model.AvailabilityStatus;
import com.vehiclerental.model.Bike;
import com.vehiclerental.model.Booking;
import com.vehiclerental.model.BookingStatus;
import com.vehiclerental.model.Car;
import com.vehiclerental.model.CostBreakdown;
import com.vehiclerental.model.Customer;
import com.vehiclerental.model.ElectricScooter;
import com.vehiclerental.model.Insurable;
import com.vehiclerental.model.Vehicle;
import com.vehiclerental.service.FleetService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Automated unit and integration test suite for the Vehicle Rental & Fleet Booking System.
 */
public class VehicleRentalTest {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("=== Running Vehicle Rental & Fleet Booking System Tests ===");

        testPolymorphismAndPricing();
        testInsurableInterface();
        testEncapsulationAndValidation();
        testMethodOverloading();
        testDatabaseAndBookingLifecycle();

        System.out.printf("%n=== Test Summary: %d passed, %d failed ===%n", passed, failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testPolymorphismAndPricing() {
        Vehicle car = new Car(1, "Camry", "Toyota", "KA-01-A-1001", 20.0,
                AvailabilityStatus.AVAILABLE, "", "Hybrid", 5, 2.50);
        Vehicle bike = new Bike(2, "MT-15", "Yamaha", "KA-01-B-2002", 8.0,
                AvailabilityStatus.AVAILABLE, "", 155, true);
        Vehicle scooter = new ElectricScooter(3, "450X", "Ather", "KA-01-E-3003", 5.0,
                AvailabilityStatus.AVAILABLE, "", 110, 0.20);

        List<Vehicle> fleet = List.of(car, bike, scooter);
        assertEquals(225.0, fleet.get(0).calculateRentalCost(10), "Car polymorphic pricing (20 + 2.5)*10");
        assertEquals(80.0, fleet.get(1).calculateRentalCost(10), "Bike polymorphic pricing 8*10");
        assertEquals(40.0, fleet.get(2).calculateRentalCost(10), "ElectricScooter EV discount 5*10*0.8");
    }

    private static void testInsurableInterface() {
        Vehicle car = new Car(1, "Civic", "Honda", "KA-01-C-1111", 15.0,
                AvailabilityStatus.AVAILABLE, "", "Petrol", 5, 3.0);
        Vehicle bike = new Bike(2, "Duke", "KTM", "KA-01-D-2222", 9.0,
                AvailabilityStatus.AVAILABLE, "", 250, false);
        Vehicle scooter = new ElectricScooter(3, "S1", "Ola", "KA-01-S-3333", 4.0,
                AvailabilityStatus.AVAILABLE, "", 120, 0.15);

        assertTrue(car instanceof Insurable, "Car implements Insurable");
        assertTrue(bike instanceof Insurable, "Bike implements Insurable");
        assertTrue(!(scooter instanceof Insurable), "ElectricScooter does not implement Insurable");

        assertEquals(18.0, ((Insurable) car).calculateInsurance(4), "Car insurance 4h = 4*4.50");
        assertEquals(7.0, ((Insurable) bike).calculateInsurance(4), "Bike insurance 4h = 4*1.75");
    }

    private static void testEncapsulationAndValidation() {
        boolean threwPrice = false;
        try {
            new Car(1, "BadCar", "Brand", "REG-1", -10.0, AvailabilityStatus.AVAILABLE, "", "Petrol", 5, 1.0);
        } catch (IllegalArgumentException e) {
            threwPrice = true;
        }
        assertTrue(threwPrice, "Negative pricePerHour rejected by encapsulation validation");

        boolean threwEmail = false;
        try {
            new Customer(0, "Test User", "invalid-email", "12345678", "DL123");
        } catch (IllegalArgumentException e) {
            threwEmail = true;
        }
        assertTrue(threwEmail, "Invalid email rejected by Customer setter validation");
    }

    private static void testMethodOverloading() {
        Vehicle car = new Car(1, "Camry", "Toyota", "KA-01-A-1001", 20.0,
                AvailabilityStatus.AVAILABLE, "", "Petrol", 5, 0.0);
        double regular24h = car.calculateRentalCost(24);
        double discounted24h = car.calculateRentalCost(24, true);
        assertEquals(480.0, regular24h, "24h regular cost = 480.0");
        assertEquals(432.0, discounted24h, "24h overloaded 10% discount cost = 432.0");
    }

    private static void testDatabaseAndBookingLifecycle() throws Exception {
        Path tempDb = Files.createTempFile("rental_test_", ".db");
        try {
            DatabaseManager db = new DatabaseManager(tempDb.toString());
            db.initializeDatabase();

            FleetService service = new FleetService(
                    new VehicleRepository(db),
                    new CustomerRepository(db),
                    new BookingRepository(db)
            );

            List<Vehicle> cars = service.searchVehicles("CAR");
            assertTrue(!cars.isEmpty(), "Seeded database contains cars");

            Vehicle target = cars.stream().filter(Vehicle::isAvailable).findFirst().orElseThrow();
            CostBreakdown quote = service.calculateQuote(target.getVehicleId(), 5, true, false);
            assertEquals(target.calculateRentalCost(5), quote.getBaseRentalCost(), "Quote base matches polymorphic cost");
            assertTrue(quote.getInsuranceCost() > 0, "Car quote includes insurance");

            Customer customer = new Customer(0, "Test Driver", "driver@test.com", "9876543210", "DL-9988");
            Booking booking = service.createBooking(target.getVehicleId(), customer, 5, true, false);
            assertEquals(BookingStatus.ACTIVE.name(), booking.getStatus().name(), "New booking is ACTIVE");

            Vehicle afterBook = service.getVehicleById(target.getVehicleId());
            assertEquals(AvailabilityStatus.RENTED.name(), afterBook.getAvailabilityStatus().name(),
                    "Vehicle becomes RENTED after booking");

            boolean doubleBookBlocked = false;
            try {
                service.createBooking(target.getVehicleId(), customer, 2, true, false);
            } catch (VehicleNotAvailableException e) {
                doubleBookBlocked = true;
            }
            assertTrue(doubleBookBlocked, "Double booking throws VehicleNotAvailableException");

            boolean invalidDurationBlocked = false;
            try {
                service.calculateQuote(target.getVehicleId(), 0, true, false);
            } catch (InvalidRentalDurationException e) {
                invalidDurationBlocked = true;
            }
            assertTrue(invalidDurationBlocked, "Zero hours throws InvalidRentalDurationException");

            Booking completed = service.completeBooking(booking.getBookingId());
            assertEquals(BookingStatus.COMPLETED.name(), completed.getStatus().name(), "Completed booking status updated");

            Vehicle afterReturn = service.getVehicleById(target.getVehicleId());
            assertEquals(AvailabilityStatus.AVAILABLE.name(), afterReturn.getAvailabilityStatus().name(),
                    "Vehicle returns to AVAILABLE after completion");
        } finally {
            Files.deleteIfExists(tempDb);
        }
    }

    private static void assertEquals(double expected, double actual, String name) {
        if (Math.abs(expected - actual) < 0.01) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.err.printf("[FAIL] %s -> expected %.2f, got %.2f%n", name, expected, actual);
        }
    }

    private static void assertEquals(String expected, String actual, String name) {
        if (expected.equals(actual)) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.err.printf("[FAIL] %s -> expected %s, got %s%n", name, expected, actual);
        }
    }

    private static void assertTrue(boolean condition, String name) {
        if (condition) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.err.println("[FAIL] " + name);
        }
    }
}
