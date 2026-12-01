package com.bookloop.threading;

import com.bookloop.data.DataStore;
import com.bookloop.persistence.FileStorageManager;

import java.io.IOException;

/**
 * Background daemon thread that periodically saves in-memory data to CSV files.
 * Uses low priority and synchronizes on the DataStore to avoid interfering with user actions.
 */
public class AutoSaveManager extends Thread {

    private final DataStore dataStore;
    private final long intervalMs;
    private volatile boolean running = true;

    @SuppressWarnings("this-escape")
    public AutoSaveManager(DataStore dataStore, long intervalMs) {
        super("AutoSave-Daemon");
        this.dataStore = dataStore;
        this.intervalMs = intervalMs;
        setDaemon(true);
        setPriority(Thread.MIN_PRIORITY);
    }

    @Override
    public void run() {
        System.out.println("[AUTO-SAVE] Background auto-save daemon started (interval: " +
                (intervalMs / 1000) + "s)");

        while (running && !isInterrupted()) {
            try {
                Thread.sleep(intervalMs);

                if (!running) break;

                synchronized (dataStore) {
                    FileStorageManager.saveStudents(dataStore.getAllStudents());
                    FileStorageManager.saveBooks(dataStore.getAllBooks());
                    FileStorageManager.saveRequests(dataStore.getAllRequests());
                    FileStorageManager.saveRatings(dataStore.getAllRatings());
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (IOException e) {
                System.err.println("[AUTO-SAVE] Error during auto-save: " + e.getMessage());
            }
        }

        System.out.println("[AUTO-SAVE] Background auto-save daemon stopped.");
    }

    public void shutdown() {
        running = false;
        interrupt();
    }
}
