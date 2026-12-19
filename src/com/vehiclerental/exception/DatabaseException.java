package com.vehiclerental.exception;

/**
 * Thrown when a JDBC or SQLite persistence operation fails.
 */
public class DatabaseException extends RentalException {
    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }
}
