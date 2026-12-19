# Vehicle Rental & Fleet Booking System (FleetPulse)

A complete, database-connected **Java OOP Microproject** featuring an embedded Java HTTP REST server, SQLite JDBC persistence, and a responsive web frontend.

## Java OOP Concepts Implemented

1. **Abstraction** (`src/com/vehiclerental/model/Vehicle.java`)
   - `abstract class Vehicle` with common attributes (`vehicleId`, `vehicleName`, `brand`, `registrationNumber`, `pricePerHour`, `availabilityStatus`, `imageUrl`), concrete `displayDetails()`, and abstract `calculateRentalCost(int hours)`.
2. **Inheritance**
   - `Car extends Vehicle`
   - `Bike extends Vehicle`
   - `ElectricScooter extends Vehicle`
3. **Polymorphism**
   - `calculateRentalCost(int hours)` overridden in each subclass:
     - `Car`: Base hourly rate + hourly fuel surcharge
     - `Bike`: Affordable hourly rate
     - `ElectricScooter`: EV eco-discount applied to hourly rate
   - Runtime dispatch through `Vehicle` references in `FleetService`.
4. **Interfaces** (`src/com/vehiclerental/model/Insurable.java`)
   - `calculateInsurance(int hours)` and `getInsuranceDetails()` implemented by `Car` and `Bike` (checked dynamically via `instanceof Insurable`).
5. **Encapsulation**
   - Private fields, constructors, validated getters/setters across `Vehicle`, `Customer`, `CostBreakdown`, and `Booking`.
6. **Additional OOP Concepts**
   - **Method Overloading**: `Vehicle.calculateRentalCost(int hours, boolean applyLongDurationDiscount)` and `FleetService.searchVehicles(...)`.
   - **Composition**: `Booking` composes `Vehicle`, `Customer`, and `CostBreakdown`; `FleetService` composes repositories.
   - **Exception Handling**: Custom `RentalException` hierarchy (`VehicleNotAvailableException`, `InvalidRentalDurationException`, `EntityNotFoundException`, `DatabaseException`).
   - **Collections**: `ArrayList`, `LinkedHashMap`, and Java Streams.

## Build, Test & Run

```powershell
# Compile and run the automated Java OOP + SQLite test suite
.\build.ps1

# Start the web application server on http://localhost:8080
.\run.ps1
```
