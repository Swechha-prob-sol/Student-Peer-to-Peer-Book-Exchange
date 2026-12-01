package com.bookloop.exception;

/**
 * Thrown when reading from or writing to local storage files fails.
 */
public class DataPersistenceException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataPersistenceException(String message) {
        super(message);
    }

    public DataPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
