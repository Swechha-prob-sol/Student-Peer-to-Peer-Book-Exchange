package com.bookloop.threading;

import com.bookloop.threading.NotificationQueue.NotificationEvent;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Daemon consumer implementing {@link Runnable} that drains {@link NotificationQueue},
 * stores per-student/global wishlist alerts in memory, and appends structured audit entries to {@code data/audit.log}.
 */
public class NotificationWorker implements Runnable {

    public static final String DEFAULT_AUDIT_LOG = "data" + File.separator + "audit.log";
    private static final int MAX_RECENT_ALERTS = 100;

    private final NotificationQueue queue;
    private final String auditLogPath;
    private final List<String> recentAlerts = new ArrayList<>();
    private final Map<String, List<String>> alertsByStudent = new HashMap<>();

    private volatile boolean running = false;
    private volatile int processedCount = 0;
    private Thread workerThread;

    public NotificationWorker(NotificationQueue queue) {
        this(queue, DEFAULT_AUDIT_LOG);
    }

    public NotificationWorker(NotificationQueue queue, String auditLogPath) {
        this.queue = queue;
        this.auditLogPath = (auditLogPath != null && !auditLogPath.trim().isEmpty())
                ? auditLogPath
                : DEFAULT_AUDIT_LOG;
    }

    public synchronized Thread start() {
        if (workerThread != null && workerThread.isAlive()) {
            return workerThread;
        }
        running = true;
        queue.reopen();
        workerThread = new Thread(this, "Notification-Worker");
        workerThread.setDaemon(true);
        workerThread.setPriority(Thread.MIN_PRIORITY);
        workerThread.start();
        return workerThread;
    }

    @Override
    public void run() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                NotificationEvent event = queue.take();
                if (event == null) {
                    break;
                }
                processEvent(event);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        running = false;
    }

    private void processEvent(NotificationEvent event) {
        String formatted = event.toAuditLine();
        synchronized (this) {
            recentAlerts.add(0, formatted);
            if (recentAlerts.size() > MAX_RECENT_ALERTS) {
                recentAlerts.remove(recentAlerts.size() - 1);
            }
            String target = event.getTargetStudentId();
            if (target != null && !target.isEmpty()) {
                List<String> studentAlerts = alertsByStudent.computeIfAbsent(
                        target.toUpperCase(), k -> new ArrayList<>());
                studentAlerts.add(0, formatted);
                if (studentAlerts.size() > MAX_RECENT_ALERTS) {
                    studentAlerts.remove(studentAlerts.size() - 1);
                }
            }
            processedCount++;
        }
        appendToAuditLog(formatted);
    }

    private void appendToAuditLog(String line) {
        File logFile = new File(auditLogPath);
        File parent = logFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(logFile, true))) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            System.err.println("[WARN] NotificationWorker failed to write audit log: " + e.getMessage());
        }
    }

    public void shutdown() {
        running = false;
        queue.close();
        Thread t = this.workerThread;
        if (t != null) {
            t.interrupt();
        }
    }

    public void join(long millis) throws InterruptedException {
        Thread t = this.workerThread;
        if (t != null) {
            t.join(millis);
        }
    }

    public synchronized List<String> getRecentAlerts() {
        return Collections.unmodifiableList(new ArrayList<>(recentAlerts));
    }

    public synchronized List<String> getAlertsForStudent(String studentId) {
        List<String> matched = new ArrayList<>();
        if (studentId == null || studentId.trim().isEmpty()) {
            return matched;
        }
        List<String> direct = alertsByStudent.get(studentId.trim().toUpperCase());
        if (direct != null) {
            matched.addAll(direct);
        }
        List<String> broadcast = alertsByStudent.get("ALL");
        if (broadcast != null) {
            matched.addAll(broadcast);
        }
        return Collections.unmodifiableList(matched);
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public String getAuditLogPath() {
        return auditLogPath;
    }

    public Thread getThread() {
        return workerThread;
    }

    public boolean isAlive() {
        return workerThread != null && workerThread.isAlive();
    }
}
