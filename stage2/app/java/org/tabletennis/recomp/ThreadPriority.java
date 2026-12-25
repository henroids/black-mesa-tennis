package org.tabletennis.recomp;

import android.os.SystemClock;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Gives the threads that matter (sound, graphics, the game's own) a higher priority; Android lets
 * an app do this for its own threads. Runs in every session: it used to be part of
 * ThreadMonitor, and so of the Performance log.
 *
 * Also writes logs/load.txt: every 30 seconds, how much processor time the app and the graphics
 * thread took. That is a few small reads, so unlike the Performance log it doesn't cost speed.
 */
final class ThreadPriority extends Thread {
    private static final long INTERVAL_MS = 5000;
    private static final int LOOKS = 2;  // a new thread may not have its name yet
    private static final int LOG_EVERY = 6;
    private volatile boolean running = true;
    private final File out;
    private final Supplier<String> state;
    private volatile String gpuThread;
    private long lastTime, lastApp, lastGpu;

    ThreadPriority(File out, Supplier<String> state) {
        super("tt-priority");
        this.out = out;
        this.state = state;
        setDaemon(true);
    }

    void shutdown() { running = false; interrupt(); }

    @Override public void run() {
        Map<String, Integer> looks = new HashMap<>();
        for (int pass = 1; running; pass++) {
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
            if (pass % LOG_EVERY == 0) mark();
            try { Thread.sleep(INTERVAL_MS); } catch (InterruptedException e) { return; }
        }
    }

    /** Writes the load since the last line, with what is switched on now. */
    synchronized void mark() {
        long now = SystemClock.elapsedRealtime(), app = android.os.Process.getElapsedCpuTime();
        long gpu = gpuThread == null ? 0 : ticks("/proc/self/task/" + gpuThread + "/stat") * 10;  // to ms
        long span = now - lastTime;
        if (lastTime != 0 && span >= 2000) {
            try (FileWriter w = new FileWriter(out, true)) {
                w.write(String.format(Locale.ROOT, "%s  %s: app %d%% of a core, graphics thread %d%%, over %d s  %s%n",
                        new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date()), state.get(),
                        (app - lastApp) * 100 / span, lastGpu == 0 ? 0 : (gpu - lastGpu) * 100 / span,
                        span / 1000, ThreadMonitor.temperature()));
            } catch (IOException ignored) { }
        }
        lastTime = now;
        lastApp = app;
        lastGpu = gpu;
    }

    private static long ticks(String stat) {
        String s = GameFiles.readFile(new File(stat));
        String[] f = s.substring(s.lastIndexOf(')') + 1).trim().split(" ");
        return f.length < 13 ? 0 : Long.parseLong(f[11]) + Long.parseLong(f[12]);  // utime + stime
    }

    private void raise(String tid) {
        String name = GameFiles.readFile(new File("/proc/self/task/" + tid + "/comm"));
        if (name.startsWith("GPU Commands")) gpuThread = tid;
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
