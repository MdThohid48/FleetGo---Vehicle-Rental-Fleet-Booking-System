package com.vehiclerental.service;

import com.vehiclerental.db.BookingRepository;
import com.vehiclerental.db.CustomerRepository;
import com.vehiclerental.db.VehicleRepository;
import com.vehiclerental.exception.DatabaseException;
import com.vehiclerental.exception.EntityNotFoundException;
import com.vehiclerental.exception.InvalidRentalDurationException;
import com.vehiclerental.exception.RentalException;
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
import com.vehiclerental.model.ThreeWheeler;
import com.vehiclerental.model.Vehicle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Core business service coordinating fleet management, polymorphic pricing,
 * insurance evaluation, and transactional booking workflows.
 */
public class FleetService {
    private final VehicleRepository vehicleRepository;
    private final CustomerRepository customerRepository;
    private final BookingRepository bookingRepository;

    public FleetService(VehicleRepository vehicleRepository,
                        CustomerRepository customerRepository,
                        BookingRepository bookingRepository) {
        this.vehicleRepository = vehicleRepository;
        this.customerRepository = customerRepository;
        this.bookingRepository = bookingRepository;
    }

    public List<Vehicle> getAllVehicles() throws DatabaseException {
        return vehicleRepository.findAll();
    }

    /**
     * Method overloading #1: filter vehicles by category only.
     */
    public List<Vehicle> searchVehicles(String category) throws DatabaseException {
        return searchVehicles(category, null, false, null);
    }

    /**
     * Method overloading #2: filter vehicles by category, max hourly price, availability, and keyword.
     */
    public List<Vehicle> searchVehicles(String category, Double maxPrice, boolean onlyAvailable, String query)
            throws DatabaseException {
        List<Vehicle> all = vehicleRepository.findAll();
        List<Vehicle> filtered = new ArrayList<>();
        String normCat = (category == null || category.isBlank() || category.equalsIgnoreCase("ALL"))
                ? null : category.trim().toUpperCase();
        String normQuery = (query == null || query.isBlank()) ? null : query.trim().toLowerCase();

        for (Vehicle v : all) {
            if (normCat != null && !v.getCategory().equalsIgnoreCase(normCat)) {
                continue;
            }
            if (onlyAvailable && !v.isAvailable()) {
                continue;
            }
            if (maxPrice != null && maxPrice > 0 && v.getPricePerHour() > maxPrice) {
                continue;
            }
            if (normQuery != null) {
                String hay = (v.getBrand() + " " + v.getVehicleName() + " " + v.getRegistrationNumber()).toLowerCase();
                if (!hay.contains(normQuery)) {
                    continue;
                }
            }
            filtered.add(v);
        }
        return filtered;
    }

    public Vehicle getVehicleById(int vehicleId) throws RentalException {
        return vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new EntityNotFoundException("Vehicle not found with ID: " + vehicleId));
    }

    public Vehicle addVehicle(Vehicle vehicle) throws DatabaseException {
        return vehicleRepository.save(vehicle);
    }

    public void updateVehicle(Vehicle vehicle) throws RentalException {
        getVehicleById(vehicle.getVehicleId());
        vehicleRepository.update(vehicle);
    }

    public void deleteVehicle(int vehicleId) throws RentalException {
        getVehicleById(vehicleId);
        if (bookingRepository.hasActiveBookingsForVehicle(vehicleId)) {
            throw new VehicleNotAvailableException("Cannot delete vehicle while it has an active booking.");
        }
        vehicleRepository.delete(vehicleId);
    }

    /**
     * Dynamically calculates rental and insurance charges using runtime polymorphism
     * and the Insurable interface.
     */
    public CostBreakdown calculateQuote(int vehicleId, int hours,
                                        boolean includeInsurance,
                                        boolean applyLongDurationDiscount) throws RentalException {
        if (hours <= 0 || hours > 720) {
            throw new InvalidRentalDurationException("Rental duration must be between 1 and 720 hours.");
        }
        Vehicle vehicle = getVehicleById(vehicleId);
        return buildCostBreakdown(vehicle, hours, includeInsurance, applyLongDurationDiscount);
    }

    private CostBreakdown buildCostBreakdown(Vehicle vehicle, int hours,
                                             boolean includeInsurance,
                                             boolean applyLongDurationDiscount) {
        double baseCost = vehicle.calculateRentalCost(hours, applyLongDurationDiscount);
        boolean insurable = vehicle instanceof Insurable;
        double insuranceCost = 0.0;
        boolean insuranceApplied = false;
        String insuranceDetails = "Not applicable for this vehicle category";

        if (insurable) {
            Insurable ins = (Insurable) vehicle;
            insuranceDetails = ins.getInsuranceDetails();
            if (includeInsurance) {
                insuranceCost = ins.calculateInsurance(hours);
                insuranceApplied = true;
            }
        }

        StringBuilder notes = new StringBuilder();
        if (vehicle instanceof Car car) {
            notes.append(String.format("Car pricing: $%.2f/hr base + $%.2f/hr %s fuel surcharge",
                    car.getPricePerHour(), car.getFuelSurchargePerHour(), car.getFuelType()));
        } else if (vehicle instanceof Bike bike) {
            notes.append(String.format("Bike pricing: $%.2f/hr affordable rate (Helmet included: %s)",
                    bike.getPricePerHour(), bike.isHelmetIncluded() ? "Yes" : "No"));
        } else if (vehicle instanceof ElectricScooter scooter) {
            notes.append(String.format("EV Scooter pricing: $%.2f/hr with %.0f%% eco-discount",
                    scooter.getPricePerHour(), scooter.getEvDiscountRate() * 100));
        } else if (vehicle instanceof ThreeWheeler tw) {
            notes.append(String.format("Three-Wheeler pricing: $%.2f/hr (%s, %d passengers)",
                    tw.getPricePerHour(), tw.getFuelType(), tw.getPassengerCapacity()));
        }

        if (applyLongDurationDiscount && hours >= 24) {
            notes.append(" + 10% 24h+ long-duration discount");
        }

        return new CostBreakdown(
                hours,
                baseCost,
                insuranceCost,
                insurable,
                insuranceApplied,
                insuranceDetails,
                notes.toString()
        );
    }

    public synchronized Booking createBooking(int vehicleId, Customer customer, int hours,
                                              boolean includeInsurance,
                                              boolean applyLongDurationDiscount) throws RentalException {
        if (hours <= 0 || hours > 720) {
            throw new InvalidRentalDurationException("Rental duration must be between 1 and 720 hours.");
        }
        Vehicle vehicle = getVehicleById(vehicleId);
        if (!vehicle.isAvailable()) {
            throw new VehicleNotAvailableException(
                    String.format("%s %s (%s) is currently %s and cannot be booked.",
                            vehicle.getBrand(), vehicle.getVehicleName(),
                            vehicle.getRegistrationNumber(), vehicle.getAvailabilityStatus()));
        }

        Customer savedCustomer = customerRepository.findOrCreate(customer);
        CostBreakdown breakdown = buildCostBreakdown(vehicle, hours, includeInsurance, applyLongDurationDiscount);
        Booking newBooking = new Booking(0, vehicle, savedCustomer, breakdown, BookingStatus.ACTIVE, null);
        Booking persisted = bookingRepository.save(newBooking);

        vehicleRepository.updateAvailability(vehicle.getVehicleId(), AvailabilityStatus.RENTED);
        persisted.getVehicle().setAvailabilityStatus(AvailabilityStatus.RENTED);
        return persisted;
    }

    public synchronized Booking completeBooking(int bookingId) throws RentalException {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Booking not found with ID: " + bookingId));
        if (booking.getStatus() != BookingStatus.ACTIVE) {
            throw new RentalException("Only ACTIVE bookings can be completed.");
        }
        bookingRepository.updateStatus(bookingId, BookingStatus.COMPLETED);
        vehicleRepository.updateAvailability(booking.getVehicle().getVehicleId(), AvailabilityStatus.AVAILABLE);
        return bookingRepository.findById(bookingId).orElse(booking);
    }

    public synchronized Booking cancelBooking(int bookingId) throws RentalException {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new EntityNotFoundException("Booking not found with ID: " + bookingId));
        if (booking.getStatus() != BookingStatus.ACTIVE) {
            throw new RentalException("Only ACTIVE bookings can be cancelled.");
        }
        bookingRepository.updateStatus(bookingId, BookingStatus.CANCELLED);
        vehicleRepository.updateAvailability(booking.getVehicle().getVehicleId(), AvailabilityStatus.AVAILABLE);
        return bookingRepository.findById(bookingId).orElse(booking);
    }

    public List<Booking> getAllBookings() throws DatabaseException {
        return bookingRepository.findAll();
    }

    public Map<String, Object> getFleetMetrics() throws DatabaseException {
        List<Vehicle> vehicles = vehicleRepository.findAll();
        List<Booking> bookings = bookingRepository.findAll();

        long available = vehicles.stream().filter(v -> v.getAvailabilityStatus() == AvailabilityStatus.AVAILABLE).count();
        long rented = vehicles.stream().filter(v -> v.getAvailabilityStatus() == AvailabilityStatus.RENTED).count();
        long maintenance = vehicles.stream().filter(v -> v.getAvailabilityStatus() == AvailabilityStatus.MAINTENANCE).count();

        long activeBookings = bookings.stream().filter(b -> b.getStatus() == BookingStatus.ACTIVE).count();
        long completedBookings = bookings.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count();
        double totalRevenue = bookings.stream()
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
                .mapToDouble(b -> b.getCostBreakdown().getTotalCost())
                .sum();

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("totalVehicles", vehicles.size());
        metrics.put("availableVehicles", available);
        metrics.put("rentedVehicles", rented);
        metrics.put("maintenanceVehicles", maintenance);
        metrics.put("totalBookings", bookings.size());
        metrics.put("activeBookings", activeBookings);
        metrics.put("completedBookings", completedBookings);
        metrics.put("totalRevenue", Math.round(totalRevenue * 100.0) / 100.0);
        return metrics;
    }

    /**
     * Executes live OOP concepts in Java and returns a structured trace for the UI inspector.
     */
    public Map<String, Object> runOopDemonstration() throws DatabaseException {
        List<Vehicle> fleet = vehicleRepository.findAll();
        int sampleHours = 10;

        List<Map<String, Object>> polymorphicDispatch = new ArrayList<>();
        for (Vehicle v : fleet) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("runtimeClass", v.getClass().getSimpleName());
            entry.put("vehicleName", v.getBrand() + " " + v.getVehicleName());
            entry.put("displayDetails", v.displayDetails());
            entry.put("cost10Hours", v.calculateRentalCost(sampleHours));
            entry.put("cost24HoursOverloadedDiscount", v.calculateRentalCost(24, true));
            entry.put("implementsInsurable", v instanceof Insurable);
            if (v instanceof Insurable ins) {
                entry.put("insurance10Hours", ins.calculateInsurance(sampleHours));
                entry.put("insuranceDetails", ins.getInsuranceDetails());
            } else {
                entry.put("insurance10Hours", 0.0);
                entry.put("insuranceDetails", "Does not implement Insurable");
            }
            polymorphicDispatch.add(entry);
        }

        String exceptionDemo;
        try {
            calculateQuote(fleet.isEmpty() ? 1 : fleet.get(0).getVehicleId(), -5, true, false);
            exceptionDemo = "No exception thrown";
        } catch (RentalException ex) {
            exceptionDemo = ex.getClass().getSimpleName() + ": " + ex.getMessage();
        }

        Map<String, Object> demo = new LinkedHashMap<>();
        demo.put("sampleHours", sampleHours);
        demo.put("polymorphicDispatch", polymorphicDispatch);
        demo.put("exceptionHandlingDemo", exceptionDemo);
        demo.put("overloadedSearchCarCount", searchVehicles("CAR").size());
        return demo;
    }
}
