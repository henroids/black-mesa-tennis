package org.tabletennis.recomp;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Sends each finished session's logs to the owner's private log repository on GitHub, so a run
 * can be looked at without a computer. If that fails, and he turned it on, his PC on the same
 * Wi-Fi gets them (PcShare). Both are off until turned on in Settings > Logs; GitHub needs a
 * fine-grained GitHub key that may write that one repository, kept only in this app's private
 * preferences on this device. Each session goes up once, as
 * logs/<device model>-<session end>.zip; one that fails is tried again next time the
 * start screen shows. The idea comes from Sunflower Seeds Native (LogUpload).
 */
final class LogUpload {
    static final String REPO = "henroids/black-mesa-tennis-logs";
    private static final String FOLDER = "logs";
    private static final int MAX_BYTES = 30 << 20;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static boolean busy;

    interface Report { void say(String message); }

    private LogUpload() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("log_upload", Context.MODE_PRIVATE);
    }

    static boolean toGitHub(Context c) { return !prefs(c).getString("key", "").isEmpty(); }

    static boolean toPc(Context c) { return prefs(c).getBoolean("pc", false); }

    static void setToPc(Context c, boolean on) { prefs(c).edit().putBoolean("pc", on).apply(); }

    static void setKey(Context c, String key) {
        prefs(c).edit().putString("key", key.trim()).apply();
    }

    /** Sends the last session if it's finished and wasn't sent yet. again: send it even so. */
    static void send(Context context, boolean again, Report report) {
        Context c = context.getApplicationContext();
        if (!toGitHub(c) && !toPc(c) || busy) return;
        File session = new File(GameFiles.logsDir(c), "tabletennis.log");
        long ended = session.lastModified();
        long sent = prefs(c).getLong("sent", 0);
        if (ended == 0) { if (again) report.say("No session to send yet."); return; }
        if (!again && ended <= sent) return;
        if (gameRunning(c)) { if (again) report.say("Close the game first."); return; }
        busy = true;
        String key = prefs(c).getString("key", "");
        if (again) report.say("Sending logs…");
        new Thread(() -> {
            String error = upload(c, key, ended, sent);
            if (error == null) prefs(c).edit().putLong("sent", Math.max(ended, sent)).apply();
            UI.post(() -> {
                busy = false;
                report.say(error == null ? "Logs sent." : "Logs not sent: " + error
                        + (again ? "." : ". Trying again next time."));
            });
        }, "tt-log-upload").start();
    }

    private static boolean gameRunning(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null || am.getRunningAppProcesses() == null) return false;
        for (ActivityManager.RunningAppProcessInfo p : am.getRunningAppProcesses()) {
            if (p.processName != null && p.processName.endsWith(":game")) return true;
        }
        return false;
    }

    /** Null when the zip is on the PC or in the repository, else why not. */
    private static String upload(Context c, String key, long ended, long sent) {
        try {
            ByteArrayOutputStream zip = new ByteArrayOutputStream();
            LogExporter.write(c, zip, sent);
            if (zip.size() > MAX_BYTES) return "too large (" + (zip.size() >> 20) + " MB)";
            String device = Build.MODEL.replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-|-$", "");
            String name = device + "-"
                    + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date(ended)) + ".zip";
            String error = key.isEmpty() ? null : toGitHub(key, name, zip.toByteArray());
            if (!key.isEmpty() && error == null || !toPc(c)) return error;
            PcShare pc = PcShare.find();
            if (pc != null) {
                pc.sendLog(name, zip.toByteArray());
                return null;
            }
            return (error == null ? "" : error + ", and ") + "no PC was found on this Wi-Fi";
        } catch (IOException e) {
            return "no connection";
        }
    }

    /** Null when the zip is in the repository, else why not. */
    private static String toGitHub(String key, String name, byte[] zip) {
        HttpURLConnection h = null;
        try {
            byte[] body = ("{\"message\":\"Table Tennis log " + name + "\",\"content\":\""
                    + Base64.encodeToString(zip, Base64.NO_WRAP) + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            h = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPO + "/contents/"
                    + FOLDER + "/" + name).openConnection();
            h.setRequestMethod("PUT");
            h.setConnectTimeout(15_000);
            h.setReadTimeout(60_000);
            h.setRequestProperty("Authorization", "Bearer " + key);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("Content-Type", "application/json");
            h.setDoOutput(true);
            h.setFixedLengthStreamingMode(body.length);
            try (OutputStream o = h.getOutputStream()) { o.write(body); }
            int code = h.getResponseCode();
            if (code == 200 || code == 201 || code == 422) return null;  // 422: it's there already
            if (code == 401) return "GitHub refused the key";
            if (code == 403 || code == 404) return "the key can't write " + REPO;
            return "GitHub answered " + code;
        } catch (IOException e) {
            return "no connection";
        } catch (RuntimeException e) {
            return "the key isn't valid text";  // e.g. a line break in the pasted key
        } finally {
            if (h != null) h.disconnect();
        }
    }
}
