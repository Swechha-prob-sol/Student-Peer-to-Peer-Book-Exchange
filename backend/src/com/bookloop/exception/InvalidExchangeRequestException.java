package com.bookloop.exception;

/**
 * Thrown when an exchange or purchase request violates transaction rules.
 */
public class InvalidExchangeRequestException extends Exception {

    private static final long serialVersionUID = 1L;

    private final String requestId;
    private final String reason;

    public InvalidExchangeRequestException(String reason) {
        super(reason);
        this.requestId = null;
        this.reason = reason;
    }

    public InvalidExchangeRequestException(String requestId, String reason) {
        super(formatMessage(requestId, reason));
        this.requestId = requestId;
        this.reason = reason;
    }

    public InvalidExchangeRequestException(String requestId, String reason, Throwable cause) {
        super(formatMessage(requestId, reason), cause);
        this.requestId = requestId;
        this.reason = reason;
    }

    private static String formatMessage(String requestId, String reason) {
        StringBuilder sb = new StringBuilder();
        sb.append("Invalid exchange request");
        if (requestId != null && !requestId.isEmpty()) {
            sb.append(" [").append(requestId).append("]");
        }
        sb.append(": ").append(reason);
        return sb.toString();
    }

    public String getRequestId() {
        return requestId;
    }

    public String getReason() {
        return reason;
    }
}
