package org.tabletennis.recomp;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Updates the app from this project's GitHub releases, which .github/workflows/release-app.yml
 * makes: tag v&lt;build&gt; with one APK that has nothing of the game in it. Android itself refuses
 * an APK signed with another key. When GitHub
 * can't be reached, the owner's PC on the same Wi-Fi can offer one (PcShare, stage 2 --wifi).
 * After Fisticuffs (henroids/fisticuffs, Apache-2.0).
 */
final class Updater {
    private static final String REPO = "henroids/black-mesa-tennis";
    private static final String RELEASES = "https://api.github.com/repos/" + REPO + "/releases?per_page=20";
    private static final String DOWNLOADS = "https://github.com/" + REPO + "/releases/download/";
    private static final Pattern TAG = Pattern.compile("v(\\d{1,6})");
    private static final Pattern PACK_ABI = Pattern.compile("<!-- pack-abi: ([0-9a-f]+) -->");
    private static final long MAX_BYTES = 256L << 20;

    static final class Release {
        int build;
        String notes;
        /** The game pack it needs, "" when the release doesn't say. */
        String packAbi;
        private PcShare pc;  // where it comes from; null: from GitHub, at url
        private String url, sha256;
        private long size;
    }

    private Updater() {}

    /** The PC's build if it is above this one, or null; its answer is update.json. */
    static Release onPc(PcShare pc, int current) throws IOException {
        try {
            JSONObject info = new JSONObject(pc.answer);
            if (info.optInt("build") <= current) return null;
            Release release = new Release();
            release.build = info.getInt("build");
            release.size = info.getLong("size");
            release.sha256 = info.getString("sha256");
            release.notes = info.optString("notes");
            release.packAbi = info.optString("abi");
            release.pc = pc;
            return release;
        } catch (JSONException e) {
            throw new IOException("the PC's answer could not be read");
        }
    }

    /** The newest GitHub release above this build, or null. Not for the main thread. */
    static Release onGitHub(int current) throws IOException {
        HttpURLConnection http = open(RELEASES);
        ByteArrayOutputStream json = new ByteArrayOutputStream();
        try (InputStream in = http.getInputStream()) {
            byte[] buffer = new byte[1 << 14];
            for (int n; (n = in.read(buffer)) > 0; ) json.write(buffer, 0, n);
        } finally {
            http.disconnect();
        }
        try {
            return newest(new String(json.toByteArray(), StandardCharsets.UTF_8), current);
        } catch (JSONException e) {
            throw new IOException("GitHub's answer could not be read");
        }
    }

    private static Release newest(String json, int current) throws JSONException {
        Release best = null;
        JSONArray releases = new JSONArray(json);
        for (int i = 0; i < releases.length(); i++) {
            JSONObject entry = releases.getJSONObject(i);
            Matcher tag = TAG.matcher(entry.optString("tag_name"));
            if (entry.optBoolean("draft") || !tag.matches()) continue;
            int build = Integer.parseInt(tag.group(1));
            if (build <= (best != null ? best.build : current)) continue;
            JSONArray assets = entry.getJSONArray("assets");
            for (int j = 0; j < assets.length(); j++) {
                JSONObject asset = assets.getJSONObject(j);
                String url = asset.optString("browser_download_url");
                String digest = asset.optString("digest");
                if (!url.startsWith(DOWNLOADS) || !url.endsWith(".apk") || !digest.startsWith("sha256:")) continue;
                String body = entry.optString("body");
                Matcher abi = PACK_ABI.matcher(body);
                best = new Release();
                best.build = build;
                best.packAbi = abi.find() ? abi.group(1) : "";
                best.notes = body.replaceAll("(?s)<!--.*?-->", "").trim();
                best.url = url;
                best.sha256 = digest.substring("sha256:".length());
                best.size = asset.optLong("size");
                break;
            }
        }
        return best;
    }

    /** Downloads and checks the APK. Not for the main thread. */
    static File download(Context c, Release release, IntConsumer percent) throws IOException {
        File folder = new File(c.getCacheDir(), "update");
        DriverManager.deleteTree(folder);
        if (!folder.mkdirs()) throw new IOException("Cannot create " + folder);
        if (release.size <= 0 || release.size > MAX_BYTES) throw new IOException("the update has an unexpected size");
        MessageDigest digest;
        try { digest = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        File apk = new File(folder, "TableTennis-" + release.build + ".apk");
        HttpURLConnection http = release.pc == null ? open(release.url) : null;
        try (InputStream in = http != null ? http.getInputStream() : release.pc.open(); OutputStream out = new FileOutputStream(apk)) {
            byte[] buffer = new byte[1 << 16];
            long done = 0;
            int shown = -1;
            for (int n; (n = in.read(buffer)) > 0 && done + n <= release.size; ) {
                done += n;
                out.write(buffer, 0, n);
                digest.update(buffer, 0, n);
                int now = (int) (done * 100 / release.size);
                if (now != shown) { shown = now; percent.accept(now); }
            }
        } finally {
            if (http != null) http.disconnect();
        }
        StringBuilder sum = new StringBuilder();
        for (byte b : digest.digest()) sum.append(String.format("%02x", b));
        if (!sum.toString().equals(release.sha256)) {
            apk.delete();
            throw new IOException("the download was damaged. Try again");
        }
        return apk;
    }

    /** Hands the APK to Android, which replaces the app and closes it. Android may ask first;
     *  failed gets the reason if nothing was installed. */
    static void install(Context context, File apk, Consumer<String> failed) throws IOException {
        Context app = context.getApplicationContext();
        PackageInstaller installer = app.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(app.getPackageName());
        params.setSize(apk.length());
        // After the first update made this way, newer Androids need no second question.
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
        }
        int id = installer.createSession(params);
        String action = app.getPackageName() + ".UPDATE_STATUS";
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context unused, Intent status) {
                if (status.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != id) return;
                int code = status.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (code == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    Intent confirm = status.getParcelableExtra(Intent.EXTRA_INTENT);
                    if (confirm != null) app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                app.unregisterReceiver(this);
                if (code == PackageInstaller.STATUS_FAILURE_ABORTED) {
                    failed.accept("The update was not installed.");
                } else if (code != PackageInstaller.STATUS_SUCCESS) {
                    failed.accept("The update could not be installed: "
                            + status.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
                }
            }
        };
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("app", 0, apk.length())) {
                byte[] buffer = new byte[1 << 16];
                for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                session.fsync(out);
            }
            IntentFilter filter = new IntentFilter(action);
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
            else app.registerReceiver(receiver, filter);
            // Mutable: Android adds the status to it.
            session.commit(PendingIntent.getBroadcast(app, id, new Intent(action).setPackage(app.getPackageName()),
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        } catch (IOException | RuntimeException e) {
            try { installer.abandonSession(id); } catch (RuntimeException ignored) { }  // already gone
            throw e;
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(url).openConnection();
        http.setConnectTimeout(10_000);
        http.setReadTimeout(30_000);
        http.setUseCaches(false);
        http.setRequestProperty("User-Agent", "black-mesa-tennis");
        int code = http.getResponseCode();
        if (code != 200) {
            http.disconnect();
            throw new IOException("GitHub answered " + code);
        }
        return http;
    }
}
