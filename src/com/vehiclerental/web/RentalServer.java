package com.vehiclerental.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.vehiclerental.db.BookingRepository;
import com.vehiclerental.db.CustomerRepository;
import com.vehiclerental.db.DatabaseManager;
import com.vehiclerental.db.UserRepository;
import com.vehiclerental.db.VehicleRepository;
import com.vehiclerental.exception.EntityNotFoundException;
import com.vehiclerental.exception.RentalException;
import com.vehiclerental.exception.VehicleNotAvailableException;
import com.vehiclerental.model.AvailabilityStatus;
import com.vehiclerental.model.Bike;
import com.vehiclerental.model.Booking;
import com.vehiclerental.model.Car;
import com.vehiclerental.model.CostBreakdown;
import com.vehiclerental.model.Customer;
import com.vehiclerental.model.ElectricScooter;
import com.vehiclerental.model.ThreeWheeler;
import com.vehiclerental.model.User;
import com.vehiclerental.model.Vehicle;
import com.vehiclerental.service.AuthService;
import com.vehiclerental.service.FleetService;
import com.vehiclerental.util.JsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * Embedded Java HTTP server exposing the Vehicle Rental REST API and serving the web frontend.
 */
public class RentalServer {
    private final FleetService fleetService;
    private final AuthService authService;
    private final Path webRoot;
    private HttpServer server;

    public RentalServer(FleetService fleetService, AuthService authService, Path webRoot) {
        this.fleetService = fleetService;
        this.authService = authService;
        this.webRoot = webRoot;
    }

    public void start(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(Executors.newFixedThreadPool(8));

        server.createContext("/api/auth/", this::handleAuth);
        server.createContext("/api/vehicles/upload-image", this::handleImageUpload);
        server.createContext("/api/vehicles", this::handleVehicles);
        server.createContext("/api/quote", this::handleQuote);
        server.createContext("/api/bookings", this::handleBookings);
        server.createContext("/api/metrics", this::handleMetrics);
        server.createContext("/api/oop-demo", this::handleOopDemo);
        server.createContext("/", this::handleStatic);

        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    public int getPort() {
        return server != null ? server.getAddress().getPort() : -1;
    }

    private void handleAuth(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        try {
            if ("POST".equalsIgnoreCase(method) && "/api/auth/register".equals(path)) {
                Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                Map<String, Object> result = authService.register(
                        asString(body.get("fullName")),
                        asString(body.get("email")),
                        asString(body.get("phone")),
                        asString(body.get("licenseNumber")),
                        asString(body.get("password")),
                        asString(body.get("role"))
                );
                sendJson(ex, 201, result);
                return;
            }
            if ("POST".equalsIgnoreCase(method) && "/api/auth/login".equals(path)) {
                Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                Map<String, Object> result = authService.login(
                        asString(body.get("email")),
                        asString(body.get("password")),
                        asString(body.get("role"))
                );
                sendJson(ex, 200, result);
                return;
            }
            if ("GET".equalsIgnoreCase(method) && "/api/auth/me".equals(path)) {
                String token = extractToken(ex);
                User user = authService.getUserFromToken(token);
                if (user == null) {
                    sendError(ex, 401, "Session expired or not signed in.");
                    return;
                }
                sendJson(ex, 200, Map.of("user", AuthService.userToPublicMap(user)));
                return;
            }
            if ("PUT".equalsIgnoreCase(method) && "/api/auth/profile".equals(path)) {
                String token = extractToken(ex);
                Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                User updated = authService.updateProfile(
                        token,
                        asString(body.get("fullName")),
                        asString(body.get("phone")),
                        asString(body.get("licenseNumber"))
                );
                sendJson(ex, 200, Map.of("user", AuthService.userToPublicMap(updated)));
                return;
            }
            if ("POST".equalsIgnoreCase(method) && "/api/auth/logout".equals(path)) {
                authService.logout(extractToken(ex));
                sendJson(ex, 200, Map.of("loggedOut", true));
                return;
            }
            sendError(ex, 404, "Auth endpoint not found.");
        } catch (IllegalArgumentException | RentalException e) {
            sendError(ex, 400, e.getMessage());
        } catch (Exception e) {
            sendError(ex, 500, "Server error: " + e.getMessage());
        }
    }

    private void handleImageUpload(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method not allowed");
            return;
        }
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            String dataUrl = asString(body.get("dataUrl"));
            if (dataUrl.isBlank() || !dataUrl.contains(",")) {
                sendError(ex, 400, "Invalid image data.");
                return;
            }
            String[] parts = dataUrl.split(",", 2);
            String meta = parts[0].toLowerCase();
            String ext = ".png";
            if (meta.contains("image/jpeg") || meta.contains("image/jpg")) ext = ".jpg";
            else if (meta.contains("image/webp")) ext = ".webp";

            byte[] imageBytes = Base64.getDecoder().decode(parts[1]);
            if (imageBytes.length > 5 * 1024 * 1024) {
                sendError(ex, 400, "Image must be smaller than 5 MB.");
                return;
            }

            Path uploadDir = webRoot.resolve("assets").resolve("uploads");
            Files.createDirectories(uploadDir);
            String fileName = "vehicle-" + UUID.randomUUID() + ext;
            Files.write(uploadDir.resolve(fileName), imageBytes);
            sendJson(ex, 201, Map.of("imageUrl", "/assets/uploads/" + fileName));
        } catch (IllegalArgumentException e) {
            sendError(ex, 400, "Invalid base64 image payload.");
        } catch (Exception e) {
            sendError(ex, 500, "Failed to save image: " + e.getMessage());
        }
    }

    private String extractToken(HttpExchange ex) {
        String auth = ex.getRequestHeaders().getFirst("Authorization");
        if (auth != null && auth.startsWith("Bearer ")) {
            return auth.substring(7).trim();
        }
        Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
        return params.getOrDefault("token", "");
    }

    private void handleVehicles(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        try {
            if ("GET".equalsIgnoreCase(method) && "/api/vehicles".equals(path)) {
                Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
                String category = params.get("category");
                String maxPriceStr = params.get("maxPrice");
                Double maxPrice = (maxPriceStr != null && !maxPriceStr.isBlank()) ? Double.parseDouble(maxPriceStr) : null;
                boolean onlyAvailable = "true".equalsIgnoreCase(params.get("available"));
                String q = params.get("q");

                List<Vehicle> vehicles = fleetService.searchVehicles(category, maxPrice, onlyAvailable, q);
                sendJson(ex, 200, vehicles);
                return;
            }

            if ("POST".equalsIgnoreCase(method) && "/api/vehicles".equals(path)) {
                Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                Vehicle vehicle = buildVehicleFromPayload(0, body);
                Vehicle created = fleetService.addVehicle(vehicle);
                sendJson(ex, 201, created);
                return;
            }

            if (path.startsWith("/api/vehicles/")) {
                int id = Integer.parseInt(path.substring("/api/vehicles/".length()));
                if ("GET".equalsIgnoreCase(method)) {
                    sendJson(ex, 200, fleetService.getVehicleById(id));
                    return;
                }
                if ("PUT".equalsIgnoreCase(method)) {
                    Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                    Vehicle vehicle = buildVehicleFromPayload(id, body);
                    fleetService.updateVehicle(vehicle);
                    sendJson(ex, 200, fleetService.getVehicleById(id));
                    return;
                }
                if ("DELETE".equalsIgnoreCase(method)) {
                    fleetService.deleteVehicle(id);
                    sendJson(ex, 200, Map.of("deleted", true, "vehicleId", id));
                    return;
                }
            }

            sendError(ex, 405, "Method not allowed");
        } catch (EntityNotFoundException e) {
            sendError(ex, 404, e.getMessage());
        } catch (VehicleNotAvailableException e) {
            sendError(ex, 409, e.getMessage());
        } catch (IllegalArgumentException | RentalException e) {
            sendError(ex, 400, e.getMessage());
        } catch (Exception e) {
            sendError(ex, 500, "Server error: " + e.getMessage());
        }
    }

    private void handleQuote(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method not allowed");
            return;
        }
        try {
            Map<String, String> params = parseQuery(ex.getRequestURI().getRawQuery());
            int vehicleId = Integer.parseInt(params.getOrDefault("vehicleId", "0"));
            int hours = Integer.parseInt(params.getOrDefault("hours", "1"));
            boolean includeInsurance = !"false".equalsIgnoreCase(params.getOrDefault("includeInsurance", "true"));
            boolean longDiscount = "true".equalsIgnoreCase(params.getOrDefault("longDiscount", "true"));

            CostBreakdown quote = fleetService.calculateQuote(vehicleId, hours, includeInsurance, longDiscount);
            sendJson(ex, 200, quote);
        } catch (EntityNotFoundException e) {
            sendError(ex, 404, e.getMessage());
        } catch (IllegalArgumentException | RentalException e) {
            sendError(ex, 400, e.getMessage());
        } catch (Exception e) {
            sendError(ex, 500, "Server error: " + e.getMessage());
        }
    }

    private void handleBookings(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        try {
            if ("GET".equalsIgnoreCase(method) && "/api/bookings/my".equals(path)) {
                User activeUser = authService.getUserFromToken(extractToken(ex));
                if (activeUser == null) {
                    sendError(ex, 401, "Please sign in to view your rental history.");
                    return;
                }
                List<Booking> myBookings = fleetService.getAllBookings().stream()
                        .filter(b -> b.getCustomer().getEmail().equalsIgnoreCase(activeUser.getEmail()))
                        .toList();
                sendJson(ex, 200, myBookings);
                return;
            }

            if ("GET".equalsIgnoreCase(method) && "/api/bookings".equals(path)) {
                sendJson(ex, 200, fleetService.getAllBookings());
                return;
            }

            if ("POST".equalsIgnoreCase(method) && "/api/bookings".equals(path)) {
                User activeUser = authService.getUserFromToken(extractToken(ex));
                if (activeUser == null) {
                    sendError(ex, 401, "Please sign in before booking a vehicle.");
                    return;
                }
                if ("ADMIN".equalsIgnoreCase(activeUser.getRole())) {
                    sendError(ex, 403, "Administrators manage the fleet and cannot make rental bookings.");
                    return;
                }
                Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
                int vehicleId = asInt(body.get("vehicleId"));
                int hours = asInt(body.get("rentalHours"));
                boolean includeInsurance = asBoolean(body.get("includeInsurance"), true);
                boolean longDiscount = asBoolean(body.get("longDiscount"), true);

                Customer customer = new Customer(
                        0,
                        activeUser.getFullName(),
                        activeUser.getEmail(),
                        activeUser.getPhone(),
                        activeUser.getLicenseNumber()
                );

                Booking created = fleetService.createBooking(vehicleId, customer, hours, includeInsurance, longDiscount);
                sendJson(ex, 201, created);
                return;
            }

            if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/bookings/") && path.endsWith("/complete")) {
                String idStr = path.substring("/api/bookings/".length(), path.length() - "/complete".length());
                Booking completed = fleetService.completeBooking(Integer.parseInt(idStr));
                sendJson(ex, 200, completed);
                return;
            }

            if ("POST".equalsIgnoreCase(method) && path.startsWith("/api/bookings/") && path.endsWith("/cancel")) {
                String idStr = path.substring("/api/bookings/".length(), path.length() - "/cancel".length());
                Booking cancelled = fleetService.cancelBooking(Integer.parseInt(idStr));
                sendJson(ex, 200, cancelled);
                return;
            }

            sendError(ex, 405, "Method not allowed");
        } catch (EntityNotFoundException e) {
            sendError(ex, 404, e.getMessage());
        } catch (VehicleNotAvailableException e) {
            sendError(ex, 409, e.getMessage());
        } catch (IllegalArgumentException | RentalException e) {
            sendError(ex, 400, e.getMessage());
        } catch (Exception e) {
            sendError(ex, 500, "Server error: " + e.getMessage());
        }
    }

    private void handleMetrics(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        try {
            sendJson(ex, 200, fleetService.getFleetMetrics());
        } catch (Exception e) {
            sendError(ex, 500, "Server error: " + e.getMessage());
        }
    }

    private void handleOopDemo(HttpExchange ex) throws IOException {
        if (handleCorsPreflight(ex)) return;
        try {
            sendJson(ex, 200, fleetService.runOopDemonstration());
        } catch (Exception e) {
            sendError(ex, 500, "Server error: " + e.getMessage());
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String rawPath = ex.getRequestURI().getPath();
        if ("/".equals(rawPath)) {
            rawPath = "/index.html";
        }
        Path target = webRoot.resolve(rawPath.substring(1)).normalize();
        if (!target.startsWith(webRoot) || !Files.exists(target) || Files.isDirectory(target)) {
            byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(404, notFound.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(notFound);
            }
            return;
        }

        String contentType = detectContentType(target.toString());
        byte[] bytes = Files.readAllBytes(target);
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private Vehicle buildVehicleFromPayload(int id, Map<String, Object> body) {
        String category = asString(body.get("category")).toUpperCase();
        String name = asString(body.get("vehicleName"));
        String brand = asString(body.get("brand"));
        String reg = asString(body.get("registrationNumber"));
        double price = asDouble(body.get("pricePerHour"));
        String statusStr = body.get("availabilityStatus") != null ? asString(body.get("availabilityStatus")) : "AVAILABLE";
        AvailabilityStatus status = AvailabilityStatus.fromString(statusStr);
        String imageUrl = body.get("imageUrl") != null ? asString(body.get("imageUrl")) : "";

        return switch (category) {
            case "CAR" -> {
                if (imageUrl.isBlank()) imageUrl = "/assets/car-sedan.png";
                String fuelType = body.get("fuelType") != null ? asString(body.get("fuelType")) : "Petrol";
                int seats = body.get("seatingCapacity") != null ? asInt(body.get("seatingCapacity")) : 5;
                double surcharge = body.get("fuelSurchargePerHour") != null ? asDouble(body.get("fuelSurchargePerHour")) : 2.50;
                yield new Car(id, name, brand, reg, price, status, imageUrl, fuelType, seats, surcharge);
            }
            case "BIKE" -> {
                if (imageUrl.isBlank()) imageUrl = "/assets/bike-sport.png";
                int cc = body.get("engineCC") != null ? asInt(body.get("engineCC")) : 150;
                boolean helmet = asBoolean(body.get("helmetIncluded"), true);
                yield new Bike(id, name, brand, reg, price, status, imageUrl, cc, helmet);
            }
            case "ELECTRIC_SCOOTER" -> {
                if (imageUrl.isBlank()) imageUrl = "/assets/scooter-ev.png";
                int range = body.get("batteryRangeKm") != null ? asInt(body.get("batteryRangeKm")) : 100;
                double discount = body.get("evDiscountRate") != null ? asDouble(body.get("evDiscountRate")) : 0.15;
                yield new ElectricScooter(id, name, brand, reg, price, status, imageUrl, range, discount);
            }
            case "THREE_WHEELER" -> {
                if (imageUrl.isBlank()) imageUrl = "/assets/scooter-ev.png";
                String fuelType = body.get("fuelType") != null ? asString(body.get("fuelType")) : "Electric";
                int cap = body.get("passengerCapacity") != null ? asInt(body.get("passengerCapacity")) : 3;
                yield new ThreeWheeler(id, name, brand, reg, price, status, imageUrl, fuelType, cap);
            }
            default -> throw new IllegalArgumentException("Unsupported vehicle category: " + category);
        };
    }

    private static boolean handleCorsPreflight(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    private static void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JsonUtil.toJson(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendError(HttpExchange ex, int status, String message) throws IOException {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("error", message);
        sendJson(ex, status, err);
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> map = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return map;
        }
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static String detectContentType(String path) {
        String p = path.toLowerCase();
        if (p.endsWith(".html")) return "text/html; charset=UTF-8";
        if (p.endsWith(".css")) return "text/css; charset=UTF-8";
        if (p.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".json")) return "application/json; charset=UTF-8";
        return "application/octet-stream";
    }

    private static String asString(Object val) {
        return val == null ? "" : String.valueOf(val);
    }

    private static int asInt(Object val) {
        if (val instanceof Number n) return n.intValue();
        if (val instanceof String s && !s.isBlank()) return Integer.parseInt(s.trim());
        throw new IllegalArgumentException("Expected an integer value.");
    }

    private static double asDouble(Object val) {
        if (val instanceof Number n) return n.doubleValue();
        if (val instanceof String s && !s.isBlank()) return Double.parseDouble(s.trim());
        throw new IllegalArgumentException("Expected a numeric value.");
    }

    private static boolean asBoolean(Object val, boolean defaultValue) {
        if (val == null) return defaultValue;
        if (val instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(val));
    }

    public static void main(String[] args) throws Exception {
        int port = 8080;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        } else if (System.getenv("PORT") != null) {
            port = Integer.parseInt(System.getenv("PORT"));
        }

        DatabaseManager dbManager = new DatabaseManager();
        dbManager.initializeDatabase();

        AuthService authService = new AuthService(new UserRepository(dbManager));
        authService.seedDefaultAccounts();

        FleetService service = new FleetService(
                new VehicleRepository(dbManager),
                new CustomerRepository(dbManager),
                new BookingRepository(dbManager)
        );

        RentalServer rentalServer = new RentalServer(service, authService, Paths.get("web").toAbsolutePath());
        rentalServer.start(port);
        System.out.println("============================================================");
        System.out.println(" Fleet Go — Vehicle Rental & Fleet Booking System");
        System.out.println(" Server running at: http://localhost:" + rentalServer.getPort());
        System.out.println(" Database Engine:   " + (dbManager.isMySql() ? "MySQL (" + dbManager.getJdbcUrl() + ")" : "SQLite"));
        System.out.println("============================================================");
    }
}
