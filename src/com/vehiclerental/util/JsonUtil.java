package com.vehiclerental.util;

import com.vehiclerental.model.Bike;
import com.vehiclerental.model.Booking;
import com.vehiclerental.model.Car;
import com.vehiclerental.model.CostBreakdown;
import com.vehiclerental.model.Customer;
import com.vehiclerental.model.ElectricScooter;
import com.vehiclerental.model.Insurable;
import com.vehiclerental.model.ThreeWheeler;
import com.vehiclerental.model.Vehicle;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight zero-dependency JSON serializer and parser for the REST API.
 */
public final class JsonUtil {
    private JsonUtil() {
    }

    public static String toJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String s) {
            return quote(s);
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Enum<?> e) {
            return quote(e.name());
        }
        if (value instanceof Vehicle v) {
            return toJson(vehicleToMap(v));
        }
        if (value instanceof Customer c) {
            return toJson(customerToMap(c));
        }
        if (value instanceof CostBreakdown cb) {
            return toJson(costBreakdownToMap(cb));
        }
        if (value instanceof Booking b) {
            return toJson(bookingToMap(b));
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) sb.append(",");
                first = false;
                sb.append(quote(String.valueOf(entry.getKey()))).append(":").append(toJson(entry.getValue()));
            }
            sb.append("}");
            return sb.toString();
        }
        if (value instanceof Collection<?> col) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : col) {
                if (!first) sb.append(",");
                first = false;
                sb.append(toJson(item));
            }
            sb.append("]");
            return sb.toString();
        }
        return quote(value.toString());
    }

    public static Map<String, Object> vehicleToMap(Vehicle v) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("vehicleId", v.getVehicleId());
        map.put("category", v.getCategory());
        map.put("vehicleName", v.getVehicleName());
        map.put("brand", v.getBrand());
        map.put("registrationNumber", v.getRegistrationNumber());
        map.put("pricePerHour", v.getPricePerHour());
        map.put("availabilityStatus", v.getAvailabilityStatus().name());
        map.put("imageUrl", v.getImageUrl());
        map.put("displayDetails", v.displayDetails());
        map.put("insurable", v instanceof Insurable);
        if (v instanceof Insurable ins) {
            map.put("insuranceDetails", ins.getInsuranceDetails());
            map.put("insurancePerHour", ins.calculateInsurance(1));
        }
        if (v instanceof Car car) {
            map.put("fuelType", car.getFuelType());
            map.put("seatingCapacity", car.getSeatingCapacity());
            map.put("fuelSurchargePerHour", car.getFuelSurchargePerHour());
        } else if (v instanceof Bike bike) {
            map.put("engineCC", bike.getEngineCC());
            map.put("helmetIncluded", bike.isHelmetIncluded());
        } else if (v instanceof ElectricScooter scooter) {
            map.put("batteryRangeKm", scooter.getBatteryRangeKm());
            map.put("evDiscountRate", scooter.getEvDiscountRate());
        } else if (v instanceof ThreeWheeler tw) {
            map.put("fuelType", tw.getFuelType());
            map.put("passengerCapacity", tw.getPassengerCapacity());
        }
        return map;
    }

    public static Map<String, Object> customerToMap(Customer c) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("customerId", c.getCustomerId());
        map.put("fullName", c.getFullName());
        map.put("email", c.getEmail());
        map.put("phone", c.getPhone());
        map.put("licenseNumber", c.getLicenseNumber());
        return map;
    }

    public static Map<String, Object> costBreakdownToMap(CostBreakdown cb) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("rentalHours", cb.getRentalHours());
        map.put("baseRentalCost", cb.getBaseRentalCost());
        map.put("insuranceCost", cb.getInsuranceCost());
        map.put("totalCost", cb.getTotalCost());
        map.put("insurable", cb.isInsurable());
        map.put("insuranceIncluded", cb.isInsuranceIncluded());
        map.put("insuranceDetails", cb.getInsuranceDetails());
        map.put("pricingNotes", cb.getPricingNotes());
        return map;
    }

    public static Map<String, Object> bookingToMap(Booking b) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("bookingId", b.getBookingId());
        map.put("vehicle", vehicleToMap(b.getVehicle()));
        map.put("customer", customerToMap(b.getCustomer()));
        map.put("costBreakdown", costBreakdownToMap(b.getCostBreakdown()));
        map.put("status", b.getStatus().name());
        map.put("createdAt", b.getCreatedAt());
        return map;
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append("\"");
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        Object parsed = new Parser(json).parseValue();
        if (parsed instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        throw new IllegalArgumentException("Expected a JSON object.");
    }

    private static final class Parser {
        private final String src;
        private int pos = 0;

        Parser(String src) {
            this.src = src;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON.");
            }
            char c = src.charAt(pos);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't', 'f' -> parseBoolean();
                case 'n' -> parseNull();
                default -> parseNumber();
            };
        }

        Map<String, Object> parseObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++; // '{'
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object val = parseValue();
                map.put(key, val);
                skipWhitespace();
                if (peek('}')) {
                    pos++;
                    break;
                }
                expect(',');
            }
            return map;
        }

        List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++; // '['
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue());
                skipWhitespace();
                if (peek(']')) {
                    pos++;
                    break;
                }
                expect(',');
            }
            return list;
        }

        String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            String hex = src.substring(pos, pos + 4);
                            sb.append((char) Integer.parseInt(hex, 16));
                            pos += 4;
                        }
                        default -> throw new IllegalArgumentException("Invalid JSON escape: \\" + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string.");
        }

        Boolean parseBoolean() {
            if (src.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (src.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException("Invalid boolean in JSON.");
        }

        Object parseNull() {
            if (src.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new IllegalArgumentException("Invalid null in JSON.");
        }

        Number parseNumber() {
            int start = pos;
            if (peek('-')) pos++;
            while (pos < src.length() && (Character.isDigit(src.charAt(pos)) || src.charAt(pos) == '.' || src.charAt(pos) == 'e' || src.charAt(pos) == 'E' || src.charAt(pos) == '+' || src.charAt(pos) == '-')) {
                if ((src.charAt(pos) == '+' || src.charAt(pos) == '-') && pos != start && src.charAt(pos - 1) != 'e' && src.charAt(pos - 1) != 'E') {
                    break;
                }
                pos++;
            }
            String num = src.substring(start, pos);
            if (num.contains(".") || num.contains("e") || num.contains("E")) {
                return Double.parseDouble(num);
            }
            return Long.parseLong(num);
        }

        void skipWhitespace() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }

        boolean peek(char expected) {
            return pos < src.length() && src.charAt(pos) == expected;
        }

        void expect(char expected) {
            if (pos >= src.length() || src.charAt(pos) != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' at position " + pos);
            }
            pos++;
        }
    }
}
