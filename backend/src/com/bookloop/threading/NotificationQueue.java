package com.bookloop.threading;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Bounded producer-consumer queue using intrinsic monitor locks ({@code synchronized},
 * {@code wait()}, and {@code notifyAll()}) with guarded {@code while} loops.
 */
public class NotificationQueue {

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Immutable notification payload published by marketplace services and consumed by {@link NotificationWorker}.
     */
    public static final class NotificationEvent {
        private final String eventType;
        private final String targetStudentId;
        private final String bookId;
        private final String message;
        private final String timestamp;

        public NotificationEvent(String eventType, String targetStudentId, String bookId, String message) {
            this.eventType = eventType != null ? eventType.trim() : "SYSTEM_ALERT";
            this.targetStudentId = targetStudentId != null ? targetStudentId.trim() : "ALL";
            this.bookId = bookId != null ? bookId.trim() : "";
            this.message = message != null ? message.trim() : "";
            this.timestamp = LocalDateTime.now().format(TS_FORMAT);
        }

        public String getEventType() {
            return eventType;
        }

        public String getTargetStudentId() {
            return targetStudentId;
        }

        public String getBookId() {
            return bookId;
        }

        public String getMessage() {
            return message;
        }

        public String getTimestamp() {
            return timestamp;
        }

        public String toAuditLine() {
            return String.format("[%s] %-18s | Target: %-8s | Book: %-8s | %s",
                    timestamp,
                    eventType,
                    targetStudentId.isEmpty() ? "ALL" : targetStudentId,
                    bookId.isEmpty() ? "-" : bookId,
                    message);
        }

        @Override
        public String toString() {
            return toAuditLine();
        }
    }

    private final Deque<NotificationEvent> queue = new ArrayDeque<>();
    private final int capacity;
    private volatile boolean closed = false;

    public NotificationQueue() {
        this(64);
    }

    public NotificationQueue(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("NotificationQueue capacity must be positive.");
        }
        this.capacity = capacity;
    }

    /**
     * Inserts an event, waiting while the bounded queue is full.
     */
    public synchronized void put(NotificationEvent event) throws InterruptedException {
        if (event == null) {
            return;
        }
        while (queue.size() >= capacity && !closed) {
            wait();
        }
        if (closed) {
            return;
        }
        queue.addLast(event);
        notifyAll();
    }

    /**
     * Convenience overload to enqueue a notification directly.
     */
    public void put(String eventType, String targetStudentId, String bookId, String message)
            throws InterruptedException {
        put(new NotificationEvent(eventType, targetStudentId, bookId, message));
    }

    /**
     * Removes and returns the next event, waiting while the queue is empty.
     * Returns {@code null} only if the queue is closed and empty.
     */
    public synchronized NotificationEvent take() throws InterruptedException {
        while (queue.isEmpty() && !closed) {
            wait();
        }
        if (queue.isEmpty() && closed) {
            return null;
        }
        NotificationEvent event = queue.removeFirst();
        notifyAll();
        return event;
    }

    public synchronized void close() {
        closed = true;
        notifyAll();
    }

    public synchronized void reopen() {
        closed = false;
        notifyAll();
    }

    public synchronized int size() {
        return queue.size();
    }

    public int getCapacity() {
        return capacity;
    }

    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }

    public synchronized boolean isFull() {
        return queue.size() >= capacity;
    }

    public boolean isClosed() {
        return closed;
    }
}
