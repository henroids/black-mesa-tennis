package org.tabletennis.recomp;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Gives the threads that matter (sound, graphics, the game's own) a higher priority; Android lets
 * an app do this for its own threads. Runs in every session: it used to be part of
 * ThreadMonitor, and so of the Performance log.
 */
final class ThreadPriority extends Thread {
    private static final long INTERVAL_MS = 5000;
    private static final int LOOKS = 2;  // a new thread may not have its name yet
    private volatile boolean running = true;

    ThreadPriority() {
        super("tt-priority");
        setDaemon(true);
    }

    void shutdown() { running = false; interrupt(); }

    @Override public void run() {
        Map<String, Integer> looks = new HashMap<>();
        while (running) {
            String[] tids = new File("/proc/self/task").list();
            if (tids != null) {
                Set<String> alive = new HashSet<>();
                for (String tid : tids) {
                    alive.add(tid);
                    int seen = looks.merge(tid, 1, Integer::sum);
                    if (seen <= LOOKS) raise(tid);
                }
                looks.keySet().retainAll(alive);
            }
            try { Thread.sleep(INTERVAL_MS); } catch (InterruptedException e) { return; }
        }
    }

    private static void raise(String tid) {
        String name = GameFiles.readFile(new File("/proc/self/task/" + tid + "/comm"));
        int priority;
        if (name.startsWith("Audio Worker") || name.startsWith("XMA Decoder")) {
            priority = android.os.Process.THREAD_PRIORITY_URGENT_AUDIO;        // -19
        } else if (name.startsWith("GPU Commands") || name.startsWith("XThread")
                || name.startsWith("Main XThread")) {
            priority = android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY;      // -8
        } else {
            return;
        }
        try {
            android.os.Process.setThreadPriority(Integer.parseInt(tid), priority);
        } catch (RuntimeException ignored) { }  // gone already
    }
}
