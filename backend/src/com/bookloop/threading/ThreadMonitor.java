package com.bookloop.threading;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility for inspecting live backend thread metadata ({@code name}, {@code priority},
 * {@code daemon}, and {@link Thread.State}).
 */
public final class ThreadMonitor {

    public static final class ThreadInfo {
        private final String name;
        private final long id;
        private final int priority;
        private final boolean daemon;
        private final boolean alive;
        private final Thread.State state;

        @SuppressWarnings("deprecation")
        public ThreadInfo(Thread thread) {
            this.name = thread.getName();
            this.id = thread.getId();
            this.priority = thread.getPriority();
            this.daemon = thread.isDaemon();
            this.alive = thread.isAlive();
            this.state = thread.getState();
        }

        public String getName() {
            return name;
        }

        public long getId() {
            return id;
        }

        public int getPriority() {
            return priority;
        }

        public boolean isDaemon() {
            return daemon;
        }

        public boolean isAlive() {
            return alive;
        }

        public Thread.State getState() {
            return state;
        }

        @Override
        public String toString() {
            return String.format("%-22s | ID: %-4d | Prio: %-2d | Daemon: %-5s | Alive: %-5s | State: %s",
                    name, id, priority, daemon, alive, state);
        }
    }

    private ThreadMonitor() {
        throw new UnsupportedOperationException("ThreadMonitor is a utility class.");
    }

    /**
     * Returns snapshots for key BookLoop backend threads ({@code main}, {@code AutoSave-Daemon},
     * {@code Notification-Worker}) plus any explicitly supplied tracked threads.
     */
    public static List<ThreadInfo> getBackendThreadsSnapshot(Thread... trackedThreads) {
        Map<String, Thread> byName = new LinkedHashMap<>();

        if (trackedThreads != null) {
            for (Thread t : trackedThreads) {
                if (t != null) {
                    byName.put(t.getName(), t);
                }
            }
        }

        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (isBackendThread(t.getName())) {
                byName.putIfAbsent(t.getName(), t);
            }
        }

        List<ThreadInfo> result = new ArrayList<>();
        for (Thread t : byName.values()) {
            result.add(new ThreadInfo(t));
        }
        result.sort(Comparator.comparing(ThreadInfo::getName));
        return result;
    }

    /**
     * Returns snapshots for all currently live JVM threads.
     */
    public static List<ThreadInfo> getAllLiveThreadsSnapshot() {
        List<ThreadInfo> result = new ArrayList<>();
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            result.add(new ThreadInfo(t));
        }
        result.sort(Comparator.comparing(ThreadInfo::getName));
        return result;
    }

    public static String formatThreadMonitorReport(Thread... trackedThreads) {
        List<ThreadInfo> threads = getBackendThreadsSnapshot(trackedThreads);
        StringBuilder sb = new StringBuilder();
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append("  BACKEND THREAD MONITOR (Thread.State, Priorities & Daemon Flags)\n");
        sb.append("--------------------------------------------------------------------------------\n");
        sb.append(String.format("  %-22s | %-6s | %-8s | %-6s | %-5s | %s%n",
                "Thread Name", "ID", "Priority", "Daemon", "Alive", "Thread.State"));
        sb.append("  -----------------------+--------+----------+--------+-------+------------------\n");
        for (ThreadInfo info : threads) {
            sb.append(String.format("  %-22s | %-6d | %-8d | %-6s | %-5s | %s%n",
                    info.getName(), info.getId(), info.getPriority(),
                    info.isDaemon(), info.isAlive(), info.getState()));
        }
        sb.append("--------------------------------------------------------------------------------\n");
        return sb.toString();
    }

    private static boolean isBackendThread(String name) {
        if (name == null) return false;
        return "main".equals(name)
                || "AutoSave-Daemon".equals(name)
                || "Notification-Worker".equals(name);
    }
}
