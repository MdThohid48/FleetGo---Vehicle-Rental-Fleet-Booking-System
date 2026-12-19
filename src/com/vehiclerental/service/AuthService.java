package com.vehiclerental.service;

import com.vehiclerental.db.UserRepository;
import com.vehiclerental.exception.DatabaseException;
import com.vehiclerental.exception.RentalException;
import com.vehiclerental.model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles salted SHA-256 password hashing, registration, login, and in-memory session tokens
 * for both USER and ADMIN roles.
 */
public class AuthService {
    private final UserRepository userRepository;
    private final Map<String, User> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void seedDefaultAccounts() throws DatabaseException {
        if (userRepository.findByEmail("admin@autoultimate.com").isEmpty()) {
            userRepository.save(new User(
                    0, "Fleet Admin", "admin@autoultimate.com", "+91 98765 00001",
                    "ADMIN-001", "ADMIN", hashPassword("admin123"), null
            ));
        }
        if (userRepository.findByEmail("demo@autoultimate.com").isEmpty()) {
            userRepository.save(new User(
                    0, "Alex Rivera", "demo@autoultimate.com", "+91 98765 12345",
                    "KA-DL-2026-4410", "USER", hashPassword("user123"), null
            ));
        }
    }

    public Map<String, Object> register(String fullName, String email, String phone,
                                        String licenseNumber, String password, String role)
            throws RentalException {
        if (role != null && role.trim().equalsIgnoreCase("ADMIN")) {
            throw new RentalException("Admin accounts cannot be registered publicly. Please sign in directly.");
        }
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters long.");
        }
        if (userRepository.findByEmail(email).isPresent()) {
            throw new RentalException("An account with this email already exists.");
        }
        String hash = hashPassword(password);
        User user = userRepository.save(new User(0, fullName, email, phone, licenseNumber, "USER", hash, null));
        return createSessionResponse(user);
    }

    public Map<String, Object> login(String email, String password, String expectedRole)
            throws RentalException {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Email and password are required.");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RentalException("Invalid email or password."));
        if (!verifyPassword(password, user.getPasswordHash())) {
            throw new RentalException("Invalid email or password.");
        }
        if (expectedRole != null && !expectedRole.isBlank()
                && !user.getRole().equalsIgnoreCase(expectedRole.trim())) {
            throw new RentalException("This account is registered as " + user.getRole()
                    + ". Please switch to the " + user.getRole() + " login tab.");
        }
        return createSessionResponse(user);
    }

    public User getUserFromToken(String token) {
        if (token == null || token.isBlank()) return null;
        return sessions.get(token.trim());
    }

    public User updateProfile(String token, String fullName, String phone, String licenseNumber)
            throws RentalException {
        User user = getUserFromToken(token);
        if (user == null) {
            throw new RentalException("Session expired. Please sign in again.");
        }
        user.setFullName(fullName);
        user.setPhone(phone);
        user.setLicenseNumber(licenseNumber);
        userRepository.updateProfile(user);
        return user;
    }

    public void logout(String token) {
        if (token != null) {
            sessions.remove(token.trim());
        }
    }

    private Map<String, Object> createSessionResponse(User user) {
        String token = UUID.randomUUID().toString() + "-" + System.currentTimeMillis();
        sessions.put(token, user);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("token", token);
        res.put("user", userToPublicMap(user));
        return res;
    }

    public static Map<String, Object> userToPublicMap(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", user.getUserId());
        map.put("fullName", user.getFullName());
        map.put("email", user.getEmail());
        map.put("phone", user.getPhone());
        map.put("licenseNumber", user.getLicenseNumber());
        map.put("role", user.getRole());
        return map;
    }

    private String hashPassword(String password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        String saltB64 = Base64.getEncoder().encodeToString(salt);
        return saltB64 + ":" + sha256(saltB64 + password);
    }

    private boolean verifyPassword(String password, String storedHash) {
        if (storedHash == null || !storedHash.contains(":")) return false;
        String[] parts = storedHash.split(":", 2);
        return sha256(parts[0] + password).equals(parts[1]);
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable.", e);
        }
    }
}
