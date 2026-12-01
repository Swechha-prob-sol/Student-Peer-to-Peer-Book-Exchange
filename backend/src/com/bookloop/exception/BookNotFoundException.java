package com.bookloop.exception;

/**
 * Thrown when a requested book ID cannot be found in the catalog.
 */
public class BookNotFoundException extends Exception {

    private static final long serialVersionUID = 1L;

    private final String bookId;

    public BookNotFoundException(String bookId) {
        super("Book not found with ID: " + bookId);
        this.bookId = bookId;
    }

    public BookNotFoundException(String bookId, String message) {
        super(message);
        this.bookId = bookId;
    }

    public BookNotFoundException(String bookId, String message, Throwable cause) {
        super(message, cause);
        this.bookId = bookId;
    }

    public String getBookId() {
        return bookId;
    }
}
