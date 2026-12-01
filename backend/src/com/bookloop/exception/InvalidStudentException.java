package com.bookloop.exception;

/**
 * Thrown when a student record is missing or fails account rules.
 */
public class InvalidStudentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String studentId;

    public InvalidStudentException(String studentId) {
        super("Invalid or unregistered student: " + studentId);
        this.studentId = studentId;
    }

    public InvalidStudentException(String studentId, String message) {
        super(message);
        this.studentId = studentId;
    }

    public InvalidStudentException(String studentId, String message, Throwable cause) {
        super(message, cause);
        this.studentId = studentId;
    }

    public String getStudentId() {
        return studentId;
    }
}
