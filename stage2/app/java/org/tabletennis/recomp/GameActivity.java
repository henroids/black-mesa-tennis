package org.tabletennis.recomp;

import android.os.Bundle;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.WindowManager;

import java.io.File;
import java.util.List;

import org.libsdl.app.SDLActivity;

/** SDL activity that hosts the recompiled game (libmain.so, from the game pack). */
public final class GameActivity extends SDLActivity {
    private static final String TAG = "TableTennis";

    /**
     * Keeps the previous session's profile and timeline (they're rewritten each run) in
     * logs/runs/, named by when that run's files were last written, so exported logs cover
     * several runs. Only the newest 8 of each are kept.
     */
    private static void archivePreviousRun(File logs) {
        File runs = new File(logs, "runs");
        String[] names = {"profile.txt", "timeline.txt", "cpu_threads.txt", "load.txt"};
        java.text.SimpleDateFormat stamp =
                new java.text.SimpleDateFormat("MM-dd_HH-mm-ss", java.util.Locale.ROOT);
        for (String name : names) {
            File f = new File(logs, name);
            if (!f.isFile()) continue;
            runs.mkdirs();
            File to = new File(runs, stamp.format(new java.util.Date(f.lastModified())) + "_" + name);
            if (!f.renameTo(to)) f.delete();
        }
        File[] all = runs.listFiles(File::isFile);
        if (all == null) return;
        for (String name : names) {
            List<File> kind = new java.util.ArrayList<>();
            for (File f : all) if (f.getName().endsWith("_" + name)) kind.add(f);
            kind.sort((a, b) -> a.getName().compareTo(b.getName()));
            for (int i = 0; i < kind.size() - 8; i++) kind.get(i).delete();
        }
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        // Everything the native side reads from the environment must be set before
        // SDLActivity.onCreate loads the libraries.
        Settings settings = Settings.load(this);
        File base = GameFiles.baseDir(this);
        setEnv("XDG_DATA_HOME", new File(base, "xdg").getAbsolutePath());
        setEnv("HOME", base.getAbsolutePath());
        if (settings.hiddenPasses == 1) setEnv("TT_DRAW_ALL_PASSES", "1");
        // The "Loading main menu" screen (drawn natively) uses the start screen's pixel font.
        File uiFont = copyAsset("fonts/Silkscreen-Regular.ttf", new File(getFilesDir(), "Silkscreen-Regular.ttf"));
        if (uiFont != null) setEnv("TT_UI_FONT", uiFont.getAbsolutePath());
        File logs = GameFiles.logsDir(this);
        logs.mkdirs();
        archivePreviousRun(logs);
        if (settings.perfLog) {
            // Native sampling profiler: writes logs/profile.txt every 10 seconds.
            setEnv("TT_PROFILE", logs.getAbsolutePath());
            copySymbolLists(new File(logs, "syms"));
        }
        // Record this session's settings (plain words + environment) so exported logs say
        // exactly what each run used.
        String described = settings.describe(DriverManager.selected(this))
                + " | App: build " + org.libsdl.app.BuildConfig.BUILD + ", game pack " + GamePack.build(this);
        Log.i(TAG, "Session settings: " + described);
        setEnv("TT_SETTINGS", described);
        File sessionLog = new File(GameFiles.logsDir(this), "sessions.txt");
        try {
            GameFiles.logsDir(this).mkdirs();
            try (java.io.FileWriter w = new java.io.FileWriter(sessionLog, true)) {
                w.write(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT)
                        .format(new java.util.Date()) + "  " + described + "\n");
            }
        } catch (java.io.IOException e) {
            Log.w(TAG, "could not write sessions.txt", e);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        chooseScreenRefresh(Settings.FPS);
        super.onCreate(savedInstanceState);
        lessCopying = settings.lessCopying;
        setLessCopying(lessCopying);
        priority = new ThreadPriority(new File(logs, "load.txt"), this::testState);
        priority.start();
        if (settings.perfLog) {
            GameFiles.logsDir(this).mkdirs();
            monitor = new ThreadMonitor(GameFiles.logsDir(this));
            monitor.start();
        }
    }

    private ThreadMonitor monitor;
    private ThreadPriority priority;
    private boolean lessCopying;

    // F22, in librexruntime.so (android_gpu_driver.cpp).
    private static native void setLessCopying(boolean on);
    private static native int lessCopyingState();

    private String lessCopyingText() {
        if (!lessCopying) return "Off";
        switch (lessCopyingState()) {
            case 2: return "On, waiting";     // starts when the game has finished loading
            case 3: return "Stopped itself";  // a missed write: as if off, for this session
            default: return "On";
        }
    }

    private String testState() {
        return "less copying " + lessCopyingText() + String.format(java.util.Locale.ROOT, ", screen %.0f Hz",
                getWindowManager().getDefaultDisplay().getRefreshRate());
    }

    private void switchLessCopying() {
        priority.mark();  // so that the load is told apart
        lessCopying = !lessCopying;
        setLessCopying(lessCopying);
        Settings s = Settings.load(this);
        s.lessCopying = lessCopying;
        s.save(this);
        renderQuit();
    }

    /** SDL asks for "any orientation" when the game window opens, which allowed portrait (and
     *  a flicker and stutter while the screen turned). Always landscape, either way up. */
    @Override
    public void setOrientationBis(int w, int h, boolean resizable, String hint) {
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    /** The game runs at 60 FPS, so ask for the screen's 60 Hz mode where there is one (each frame
     *  then stays on screen for exactly one refresh). Logged either way. */
    private void chooseScreenRefresh(int fps) {
        android.view.Display display = getWindowManager().getDefaultDisplay();
        android.view.Display.Mode current = display.getMode();
        android.view.Display.Mode best = null;
        StringBuilder modes = new StringBuilder();
        for (android.view.Display.Mode m : display.getSupportedModes()) {
            modes.append(String.format(java.util.Locale.ROOT, " %dx%d@%.0f", m.getPhysicalWidth(),
                    m.getPhysicalHeight(), m.getRefreshRate()));
            if (m.getPhysicalWidth() != current.getPhysicalWidth()
                    || m.getPhysicalHeight() != current.getPhysicalHeight()) continue;
            float hz = m.getRefreshRate();
            boolean fits = Math.abs(hz - fps) < 1f;
            if (fits) best = m;
        }
        Log.i(TAG, "Screen modes:" + modes + "; current " + current.getRefreshRate() + " Hz; for "
                + fps + " FPS using " + (best != null ? best.getRefreshRate() + " Hz" : "the system's choice"));
        if (best != null) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.preferredDisplayModeId = best.getModeId();
            getWindow().setAttributes(lp);
        }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
            // SDL can re-apply its own window flags after focus changes; hide again shortly after.
            getWindow().getDecorView().postDelayed(this::hideSystemBars, 600);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        hideSystemBars();
    }

    /** Hide the status bar and the gesture/navigation bar while the game runs. */
    private void hideSystemBars() {
        if (android.os.Build.VERSION.SDK_INT < 30) return;
        android.view.WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.hide(android.view.WindowInsets.Type.systemBars());
        c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    // ------------------------------------------------------------ return to start screen

    private boolean selectHeld, startHeld, thumbLHeld, thumbRHeld;
    private android.app.Dialog quitDialog;

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        int code = event.getKeyCode();
        boolean down = event.getAction() == android.view.KeyEvent.ACTION_DOWN;
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_SELECT) selectHeld = down;
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_START) startHeld = down;
        // Both stick buttons (L3 + R3) together: screenshot. Each press still reaches the game.
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_THUMBL) {
            if (down && event.getRepeatCount() == 0 && thumbRHeld) takeScreenshot();
            thumbLHeld = down;
        }
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_THUMBR) {
            if (down && event.getRepeatCount() == 0 && thumbLHeld) takeScreenshot();
            thumbRHeld = down;
        }
        if (quitDialog == null || !quitDialog.isShowing()) {
            if (down && selectHeld && startHeld) {
                selectHeld = startHeld = false;
                showQuitDialog();
                return true;
            }
            if (code == android.view.KeyEvent.KEYCODE_BACK) {
                if (down && event.getRepeatCount() == 0) showQuitDialog();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() { showQuitDialog(); }

    // ------------------------------------------------------------ screenshots (L3 + R3)

    private final android.os.Handler shotHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    /** Copies the game surface and saves it to Pictures/TableTennis (shows in the gallery). */
    private void takeScreenshot() {
        final android.view.SurfaceView surface = mSurface;
        if (surface == null || surface.getWidth() == 0 || surface.getHeight() == 0) return;
        final android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                surface.getWidth(), surface.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
        android.view.PixelCopy.request(surface, bitmap, result -> {
            if (result != android.view.PixelCopy.SUCCESS) {
                toast("Screenshot failed");
                return;
            }
            new Thread(() -> {
                String name = "tt_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",
                        java.util.Locale.ROOT).format(new java.util.Date()) + ".png";
                android.content.ContentValues values = new android.content.ContentValues();
                values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
                values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TableTennis");
                android.net.Uri uri = getContentResolver().insert(
                        android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                boolean ok = false;
                if (uri != null) {
                    try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                        ok = out != null && bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
                    } catch (java.io.IOException e) {
                        Log.w(TAG, "screenshot not saved", e);
                    }
                }
                bitmap.recycle();
                final boolean saved = ok;
                runOnUiThread(() -> toast(saved ? "Screenshot saved: Pictures/TableTennis/" + name
                                                : "Screenshot failed"));
            }, "tt-screenshot").start();
        }, shotHandler);
    }

    private void toast(String text) {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_SHORT).show();
    }

    // Return-to-start pop-up in the start screen's look (Board): mint on the selected row, A to
    // select, B to keep playing.
    private int quitChoice;  // 0 = keep playing, 1 = less copying (test), 2 = return
    private android.widget.TextView[] quitRows;

    private void showQuitDialog() {
        if (quitDialog != null && quitDialog.isShowing()) return;
        Board.init(this);
        android.widget.LinearLayout panel = new android.widget.LinearLayout(this);
        panel.setOrientation(android.widget.LinearLayout.VERTICAL);
        panel.setBackground(Board.box(this, Board.CELL, Board.LINE, 2));

        android.widget.TextView title = Board.label(this, "Table Tennis", 14, Board.ON_STRIP);
        title.setBackgroundColor(Board.STRIP);
        title.setPadding(dp(16), dp(10), dp(16), dp(10));
        panel.addView(title, new android.widget.LinearLayout.LayoutParams(-1, -2));
        android.widget.TextView note = Board.text(this,
                "Returning to the start screen closes the game. The current match is lost.", 14, Board.LABEL, 400);
        note.setPadding(dp(16), dp(12), dp(16), dp(10));
        panel.addView(note);

        String[] labels = {"Keep playing", "", "Return to start screen"};
        quitRows = new android.widget.TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            android.widget.TextView row = Board.text(this, labels[i], 16, Board.TEXT, 600);
            row.setPadding(dp(16), dp(10), dp(16), dp(10));
            final int index = i;
            row.setOnClickListener(v -> {
                if (quitChoice == index) chooseQuit(); else { quitChoice = index; renderQuit(); }
            });
            row.setFocusable(false);
            row.setDefaultFocusHighlightEnabled(false);
            quitRows[i] = row;
            panel.addView(row, new android.widget.LinearLayout.LayoutParams(-1, -2));
        }

        quitDialog = new android.app.Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        android.widget.FrameLayout dim = new android.widget.FrameLayout(this);
        dim.setBackgroundColor(android.graphics.Color.argb(170, 0, 0, 0));
        android.widget.FrameLayout.LayoutParams plp = new android.widget.FrameLayout.LayoutParams(
                dp(360), -2, android.view.Gravity.CENTER);
        dim.addView(panel, plp);
        quitDialog.setContentView(dim);
        quitDialog.setOnDismissListener(d -> hideSystemBars());
        quitDialog.setOnKeyListener((d, keyCode, event) -> {
            if (event.getAction() != android.view.KeyEvent.ACTION_DOWN) return true;
            switch (keyCode) {
                case android.view.KeyEvent.KEYCODE_DPAD_UP:
                case android.view.KeyEvent.KEYCODE_DPAD_LEFT:
                    quitChoice = (quitChoice + 2) % 3; renderQuit(); return true;
                case android.view.KeyEvent.KEYCODE_DPAD_DOWN:
                case android.view.KeyEvent.KEYCODE_DPAD_RIGHT:
                    quitChoice = (quitChoice + 1) % 3; renderQuit(); return true;
                case android.view.KeyEvent.KEYCODE_BUTTON_A:
                case android.view.KeyEvent.KEYCODE_DPAD_CENTER:
                case android.view.KeyEvent.KEYCODE_ENTER:
                case android.view.KeyEvent.KEYCODE_BUTTON_START:
                    chooseQuit(); return true;
                case android.view.KeyEvent.KEYCODE_BUTTON_B:
                case android.view.KeyEvent.KEYCODE_BACK:
                    d.dismiss(); return true;
                default:
                    return true;
            }
        });
        quitChoice = 0;
        renderQuit();
        quitDialog.show();
        android.view.Window w = quitDialog.getWindow();
        if (w != null) {
            w.setLayout(-1, -1);
            if (android.os.Build.VERSION.SDK_INT >= 30 && w.getInsetsController() != null) {
                w.getInsetsController().hide(android.view.WindowInsets.Type.systemBars());
            }
        }
    }

    private void renderQuit() {
        if (quitRows == null) return;
        quitRows[1].setText("Test: less copying: " + lessCopyingText());
        for (int i = 0; i < quitRows.length; i++) {
            boolean on = i == quitChoice;
            quitRows[i].setBackgroundColor(on ? Board.MINT : Board.CELL);
            quitRows[i].setTextColor(on ? Board.BG : Board.TEXT);
        }
    }

    private void chooseQuit() {
        if (quitChoice == 2) returnToLauncher();
        else if (quitChoice == 1) switchLessCopying();
        else if (quitDialog != null) quitDialog.dismiss();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void returnToLauncher() {
        android.content.Intent home = new android.content.Intent(this, LauncherActivity.class)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                        | android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP);
        // Clear the "custom driver in use" marker first: the runtime's own shutdown can
        // abort while closing, which made the launcher think the driver had crashed and
        // silently switch back to the system driver.
        new File(DriverManager.root(this), "custom-driver-starting").delete();
        if (monitor != null) monitor.shutdown();
        if (priority != null) priority.shutdown();
        startActivity(home);
        // End the game process right away instead of running the native shutdown.
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    @Override protected String[] getLibraries() {
        // SDL3 is linked into the runtime library, which also carries its JNI entry points.
        return new String[]{"c++_shared", "rexruntime"};
    }

    /** The game's own code isn't in the app: it comes from the game pack. */
    @Override public void loadLibraries() {
        super.loadLibraries();
        System.load(getMainSharedObject());
    }

    @Override protected String getMainSharedObject() { return GamePack.library(this).getAbsolutePath(); }

    @Override protected String[] getArguments() {
        File iso = GameFiles.findIso(this);
        List<String> args = Settings.load(this).toArguments(iso == null ? null : iso.getAbsolutePath());
        Log.i(TAG, "Launching with " + args);
        return args.toArray(new String[0]);
    }

    @Override protected void onDestroy() {
        if (monitor != null) monitor.shutdown();
        if (priority != null) priority.shutdown();
        super.onDestroy();
        // The game runs in its own ":game" process. End it when the game closes so the
        // next launch starts clean (fresh runtime, freshly chosen GPU driver).
        if (isFinishing()) {
            // Normal exit: clear the "custom driver in use" marker. killProcess skips the
            // native atexit handler that would otherwise remove it, which made the launcher
            // think every session had crashed and fall back to the system driver.
            new File(DriverManager.root(this), "custom-driver-starting").delete();
            android.os.Process.killProcess(android.os.Process.myPid());
        }
    }

    /** Copies the runtime libraries' symbol lists (assets/syms) next to the logs once, so an
     *  exported log zip can be symbolized. SDK code only; no game code. */
    private void copySymbolLists(File dir) {
        try {
            String[] names = getAssets().list("syms");
            if (names == null) return;
            dir.mkdirs();
            for (String name : names) {
                File out = new File(dir, name);
                if (out.isFile() && out.length() > 0) continue;
                try (java.io.InputStream in = getAssets().open("syms/" + name);
                     java.io.OutputStream o = new java.io.FileOutputStream(out)) {
                    byte[] buf = new byte[1 << 16];
                    int n;
                    while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
                }
            }
        } catch (java.io.IOException e) {
            Log.w(TAG, "symbol lists not copied", e);
        }
    }

    /** Copies one APK asset to a file once; returns the file, or null if it couldn't. */
    private File copyAsset(String asset, File out) {
        if (out.isFile() && out.length() > 0) return out;
        try (java.io.InputStream in = getAssets().open(asset);
             java.io.OutputStream o = new java.io.FileOutputStream(out)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
            return out;
        } catch (java.io.IOException e) {
            Log.w(TAG, "asset not copied: " + asset, e);
            out.delete();
            return null;
        }
    }

    private static void setEnv(String name, String value) {
        try {
            Os.setenv(name, value, true);
        } catch (ErrnoException e) {
            Log.w(TAG, "setenv " + name + " failed", e);
        }
    }
}
