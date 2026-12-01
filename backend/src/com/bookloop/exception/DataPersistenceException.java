package com.bookloop.exception;

// file read/write fail hone pe ye custom exception use hota h
public class DataPersistenceException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DataPersistenceException(String message) {
        super(message);
    }

    public DataPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
