package org.tabletennis.recomp;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Presentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.libsdl.app.BuildConfig;
import org.libsdl.app.R;  // the app's namespace is org.libsdl.app

/**
 * The start screen: Home (the game with its Play button, and the main settings as status boxes)
 * and Settings (sections at the left, the section's rows at the right). Layout and look are those
 * of the owner's Sunflower Seeds Native (see Board). A device's second screen shows a title card.
 */
public final class LauncherActivity extends Activity {
    private static final int REQUEST_ISO = 1;
    private static final int REQUEST_DRIVER = 2;
    private static final int REQUEST_LOGS = 3;
    private static final int REQUEST_PACK = 4;

    private static final int PAGE_DP = 900, SIDEBAR_DP = 196, GUTTER_DP = 20;
    private static final long MESSAGE_MS = 9000;
    private static final String[] RESOLUTIONS = {"720p", "1440p"};
    private static final String[] AA = {"Off", "FXAA", "FXAA+"};

    /** The Settings sections: name, icon. */
    private static final String[] SECTIONS = {"Game", "Graphics", "GPU driver", "Logs", "App"};
    private static final int[] SECTION_ICONS = {R.drawable.sb_game, R.drawable.sb_graphics,
            R.drawable.sb_driver, R.drawable.sb_logs, R.drawable.sb_app};
    private static final int GAME = 0, GRAPHICS = 1, DRIVER = 2, LOGS = 3, APP = 4;

    private Settings settings;
    private List<String> driverIds = new ArrayList<>();
    private String driver = DriverManager.SYSTEM;
    private boolean busy;
    private String isoProgress;

    private PongView board;
    private FrameLayout pages;
    private View home;            // null while Settings shows
    private TextView clock, message, discLine, play, updateButton;
    private static boolean updateChecked;       // once each time the app is opened
    private static Updater.Release update;
    private String updateProgress;              // while an update is downloaded and installed
    private Board.Cell resolutionCell, aaCell, driverCell, fpsCell;
    private int section = GAME;
    private LinearLayout pane;    // the section's rows; null while Home shows
    private final List<View> rowViews = new ArrayList<>();
    private final List<View> entries = new ArrayList<>();
    private TitleCard titleCard;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() { updateClock(); handler.postDelayed(this, 15000); }
    };
    private final Runnable hideMessage = () -> message.setVisibility(View.GONE);

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Board.init(this);
        settings = Settings.load(this);
        clearShaderCacheAfterUpdate();
        GameFiles.prepareFolders(this);
        loadDrivers();

        FrameLayout root = new FrameLayout(this);
        board = new PongView(this);
        root.addView(board, new FrameLayout.LayoutParams(-1, -1));
        pages = new FrameLayout(this);
        root.addView(pages, new FrameLayout.LayoutParams(-1, -1));
        message = Board.text(this, "", 14, Board.TEXT, 400);
        message.setBackground(Board.box(this, Board.CELL, Board.LINE, 2));
        message.setPadding(dp(16), dp(9), dp(16), dp(9));
        message.setMaxLines(3);
        message.setVisibility(View.GONE);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        mp.setMargins(dp(GUTTER_DP), 0, dp(GUTTER_DP), dp(14));
        root.addView(message, mp);
        setContentView(root);
        Board.watchFocus(getWindow());
        showHome(false);

        String crashed = DriverManager.consumeCrashMarker(this);
        if (crashed != null) {
            try { DriverManager.select(this, DriverManager.SYSTEM); } catch (Exception ignored) { }
            loadDrivers();
            say("Last session with " + crashed + " didn't close cleanly. Using system driver.");
            refresh();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        hideSystemBars();
        handler.post(tick);
        board.setRunning(true);
        if (!busy) { loadDrivers(); refresh(); }
        showTitleCard();
        if (!updateChecked) { updateChecked = true; checkForUpdate(false); }
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        board.setRunning(false);
        if (titleCard != null) { titleCard.dismiss(); titleCard = null; }
        super.onPause();
    }

    // ------------------------------------------------------------------ Home

    private void showHome(boolean fromSettings) {
        pane = null;
        rowViews.clear();
        entries.clear();
        LinearLayout page = column();

        // The purple strip: name, clock and battery, the Settings gear.
        LinearLayout strip = row();
        strip.setBackgroundColor(Board.STRIP);
        strip.setPadding(dp(16), dp(5), dp(8), dp(5));
        TextView title = Board.label(this, "Table Tennis", 20, Board.ON_STRIP);
        title.setSingleLine();
        strip.addView(title);
        TextView build = Board.label(this, "Build " + BuildConfig.BUILD, 11, Board.MINT);
        build.setSingleLine();
        build.setGravity(Gravity.CENTER);
        build.setBackgroundColor(Board.BG);
        build.setPadding(dp(10), 0, dp(10), 0);
        build.setContentDescription("Build " + BuildConfig.BUILD + ", check for updates");
        Board.press(build, v -> { if (busy) return; if (update == null) checkForUpdate(true); else installUpdate(); });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, dp(34));
        bp.leftMargin = dp(12);
        strip.addView(build, bp);
        strip.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        clock = Board.label(this, "", 11, Board.ON_STRIP);
        clock.setPadding(0, 0, dp(14), 0);
        strip.addView(clock);
        LinearLayout gear = new LinearLayout(this);
        gear.setOrientation(LinearLayout.VERTICAL);
        gear.setGravity(Gravity.CENTER_HORIZONTAL);
        gear.setPadding(dp(6), dp(3), dp(6), dp(3));
        gear.addView(Board.tile(this, R.drawable.sb_settings), new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView caption = Board.text(this, "Settings", 10, Board.MINT, 700);
        caption.setPadding(0, dp(2), 0, 0);
        caption.setSingleLine();
        // Without this a vertical row gives it the icon's width, which cut the word off.
        gear.addView(caption, new LinearLayout.LayoutParams(-2, -2));
        gear.setContentDescription("Settings");
        Board.press(gear, v -> showSettings(section));
        strip.addView(gear);
        page.addView(strip);

        // The game's card.
        LinearLayout card = row();
        card.setBackground(Board.box(this, Board.CELL, Board.LINE, 2));
        card.setPadding(dp(14), dp(14), dp(18), dp(14));
        View logo = Board.image(this, R.drawable.sb_logo);
        logo.setBackgroundColor(Board.SLATE);
        logo.setPadding(dp(8), dp(8), dp(8), dp(8));
        card.addView(logo, new LinearLayout.LayoutParams(dp(116), dp(116)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(18), 0, dp(14), 0);
        TextView name = Board.text(this, "Rockstar Table Tennis", 22, Board.TEXT, 700);
        name.setMaxLines(2);
        words.addView(name);
        discLine = Board.text(this, "", 14, Board.LABEL, 400);
        discLine.setPadding(0, dp(4), 0, 0);
        discLine.setMaxLines(2);
        words.addView(discLine);
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        play = Board.button(this, "Play", v -> playOrChoose());
        play.setFocusedByDefault(true);
        card.addView(play, new LinearLayout.LayoutParams(-2, dp(56)));
        add(page, card, 14);

        // The main settings as boxes; a press changes the value (Driver opens its page).
        resolutionCell = new Board.Cell(this, "Resolution", Board.MINT, v -> {
            settings.resolution = (settings.resolution + 1) % RESOLUTIONS.length; changed(); });
        aaCell = new Board.Cell(this, "Anti-aliasing", Board.LAVENDER, v -> {
            settings.aa = (settings.aa + 1) % AA.length; changed(); });
        driverCell = new Board.Cell(this, "Driver", Board.MINT, v -> showSettings(DRIVER));
        fpsCell = new Board.Cell(this, "Show FPS", Board.LAVENDER, v -> {
            settings.showFps = !settings.showFps; changed(); });
        LinearLayout cells = new LinearLayout(this);
        Board.Cell[] all = {resolutionCell, aaCell, driverCell, fpsCell};
        for (int i = 0; i < all.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i > 0) lp.leftMargin = dp(8);
            cells.addView(all[i].view, lp);
        }
        add(page, cells, 14);

        updateButton = Board.button(this, "Update", v -> installUpdate());
        updateButton.setVisibility(View.GONE);
        add(page, updateButton, 14);

        show(scroll(page));
        home = page;
        refresh();
        (fromSettings ? gear : play).requestFocus();
    }

    private void playOrChoose() {
        if (busy) { say("Wait for the copy to finish."); return; }
        if (GameFiles.findIso(this) == null) pick(REQUEST_ISO);
        else if (!GamePack.usable(this)) pick(REQUEST_PACK);
        else launch();
    }

    // ------------------------------------------------------------------ Settings

    private void showSettings(int which) {
        home = null;
        clock = null;
        entries.clear();
        LinearLayout page = column();
        page.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = row();
        TextView back = Board.text(this, "‹", 24, Board.TEXT, 700);
        back.setGravity(Gravity.CENTER);
        back.setIncludeFontPadding(false);
        back.setBackground(Board.box(this, Board.TINT, Board.LINE, 1));
        back.setContentDescription("Back");
        Board.press(back, v -> showHome(true));
        head.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView title = Board.label(this, "Settings", 15, Board.TEXT);
        title.setPadding(dp(12), 0, 0, 0);
        title.setSingleLine();
        head.addView(title);
        side.addView(head);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackground(Board.box(this, Board.CELL, Board.LINE, 2));
        list.setPadding(dp(5), dp(5), dp(5), dp(5));
        for (int i = 0; i < SECTIONS.length; i++) {
            final int index = i;
            LinearLayout e = row();
            e.setPadding(dp(9), 0, dp(9), 0);
            e.setId(View.generateViewId());
            e.addView(Board.image(this, SECTION_ICONS[i]), new LinearLayout.LayoutParams(dp(26), dp(26)));
            TextView t = Board.text(this, SECTIONS[i], 15, Board.TEXT, 600);
            t.setPadding(dp(10), 0, 0, 0);
            t.setSingleLine();
            e.addView(t);
            Board.press(e, v -> showSection(index));
            list.addView(e, new LinearLayout.LayoutParams(-1, dp(44)));
            entries.add(e);
        }
        entries.get(entries.size() - 1).setNextFocusDownId(entries.get(entries.size() - 1).getId());
        add(side, list, 8);
        page.addView(scroll(side), new LinearLayout.LayoutParams(dp(SIDEBAR_DP), -1));

        pane = new LinearLayout(this);
        pane.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0, -1, 1f);
        pp.leftMargin = dp(18);
        page.addView(scroll(pane), pp);

        show(page);
        showSection(which);
        entries.get(which).requestFocus();
    }

    private void showSection(int which) {
        section = which;
        for (int i = 0; i < entries.size(); i++) {
            boolean on = i == which;
            LinearLayout e = (LinearLayout) entries.get(i);
            e.setBackgroundColor(on ? Board.MINT : Color.TRANSPARENT);
            e.setSelected(on);
            e.getChildAt(0).setBackgroundColor(on ? Board.BG : Color.TRANSPARENT);  // amber on mint is hard to see
            ((TextView) e.getChildAt(1)).setTextColor(on ? Board.BG : Board.TEXT);
        }
        fillSection();
    }

    /** Builds the section's rows; the focused row keeps the focus. */
    private void fillSection() {
        int focused = rowViews.indexOf(getCurrentFocus());
        pane.removeAllViews();
        rowViews.clear();
        TextView title = Board.label(this, SECTIONS[section], 15, Board.LAVENDER);
        title.setGravity(Gravity.CENTER_VERTICAL);
        pane.addView(title, new LinearLayout.LayoutParams(-2, dp(42)));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Board.box(this, Board.CELL, Board.LINE, 2));
        card.setPadding(dp(5), dp(5), dp(5), dp(5));
        add(pane, card, 8);
        switch (section) {
            case GAME: gameRows(card); break;
            case GRAPHICS: graphicsRows(card); break;
            case DRIVER: driverRows(card); break;
            case LOGS: logRows(card); break;
            default: appRows(card);
        }
        // The D-pad: left goes to the selected section, up and down stay in the rows.
        int entry = entries.get(section).getId();
        for (View r : rowViews) r.setNextFocusLeftId(entry);
        rowViews.get(0).setNextFocusUpId(rowViews.get(0).getId());
        View last = rowViews.get(rowViews.size() - 1);
        last.setNextFocusDownId(last.getId());
        for (View e : entries) e.setNextFocusRightId(rowViews.get(0).getId());
        if (focused >= 0) rowViews.get(Math.min(focused, rowViews.size() - 1)).requestFocus();
    }

    private void gameRows(LinearLayout card) {
        File iso = GameFiles.findIso(this);
        settingRow(card, R.drawable.sb_disc, "Game disc", isoProgress != null ? isoProgress
                : iso == null ? "None yet. Choose your own Table Tennis ISO." : iso.getName() + " · " + size(iso),
                () -> { if (busy) say("Wait for the copy to finish."); else pick(REQUEST_ISO); });
        settingRow(card, R.drawable.sb_import, "Game pack", packLine(),
                () -> { if (busy) say("Wait for the copy to finish."); else pick(REQUEST_PACK); });
    }

    private String packLine() {
        switch (GamePack.state(this)) {
            case MISSING: return "None yet. Choose " + GamePack.FILE_NAME + " from your own build.";
            case INCOMPATIBLE: return "Build " + GamePack.build(this) + " is too old for this app. Build it again on your PC.";
            case OLD: return "Build " + GamePack.build(this) + ", works. A newer one can be built on your PC.";
            default: return "Build " + GamePack.build(this) + ", ready";
        }
    }

    private void graphicsRows(LinearLayout card) {
        settingRow(card, R.drawable.sb_resolution, "Resolution", Settings.RESOLUTION_LABELS[settings.resolution],
                () -> { settings.resolution = (settings.resolution + 1) % RESOLUTIONS.length; changed(); });
        settingRow(card, R.drawable.sb_aa, "Anti-aliasing", Settings.AA_LABELS[settings.aa],
                () -> { settings.aa = (settings.aa + 1) % AA.length; changed(); });
        settingRow(card, R.drawable.sb_fps, "Show FPS", onOff(settings.showFps),
                () -> { settings.showFps = !settings.showFps; changed(); });
        settingRow(card, R.drawable.sb_passes, "Hidden passes", Settings.HIDDEN_PASS_LABELS[settings.hiddenPasses],
                () -> { settings.hiddenPasses = 1 - settings.hiddenPasses; changed(); });
    }

    private void driverRows(LinearLayout card) {
        for (String id : driverIds) {
            boolean on = id.equals(driver);
            settingRow(card, on ? R.drawable.sb_selected : R.drawable.sb_driver, driverLabel(id),
                    on ? "In use" : "Use this driver", () -> {
                        try { DriverManager.select(this, id); } catch (Exception e) { say("Couldn't save driver choice."); }
                        loadDrivers();
                        refresh();
                    });
        }
        settingRow(card, R.drawable.sb_import, "Import driver", "Add a driver package (.zip or .adpkg)",
                () -> { if (busy) say("Wait for the copy to finish."); else pick(REQUEST_DRIVER); });
        if (!DriverManager.SYSTEM.equals(driver)) {
            settingRow(card, R.drawable.sb_remove, "Remove driver", driverLabel(driver), this::removeDriver);
        }
    }

    private void logRows(LinearLayout card) {
        settingRow(card, R.drawable.sb_perflog, "Performance log", settings.perfLog
                        ? "On: for tests only, it slows the game" : "Off",
                () -> { settings.perfLog = !settings.perfLog; changed(); });
        settingRow(card, R.drawable.sb_send, "Send logs", LogUpload.ready(this)
                        ? "Press to send the newest session and any not sent yet" : "Needs a GitHub key first",
                () -> { if (LogUpload.ready(this)) LogUpload.send(this, this::say); else logKeyDialog(); });
        settingRow(card, R.drawable.sb_perflog, "GitHub key", LogUpload.toGitHub(this)
                ? "Saved on this device" : "None", this::logKeyDialog);
        settingRow(card, R.drawable.sb_export, "Export logs", "Save a zip on this device", this::exportLogs);
        settingRow(card, R.drawable.sb_send, "Backup: logs to your PC", LogUpload.toPc(this)
                        ? "On: over Wi-Fi, when GitHub doesn't work" : "Off",
                () -> {
                    LogUpload.setToPc(this, !LogUpload.toPc(this));
                    refresh();
                });
    }

    private void appRows(LinearLayout card) {
        settingRow(card, R.drawable.sb_import, updateProgress != null || update == null
                        ? "Check for updates" : "Update to build " + update.build,
                updateProgress != null ? updateProgress : "This is build " + BuildConfig.BUILD,
                () -> { if (update == null) checkForUpdate(true); else installUpdate(); });
        settingRow(card, R.drawable.sb_app, "About", "Credits and licences", this::aboutDialog);
        settingRow(card, R.drawable.sb_quit, "Quit", "Close the app", this::quitApp);
    }

    private void aboutDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("About")
                .setMessage("Black Mesa Tennis, build " + BuildConfig.BUILD + ". An unofficial fan project, not "
                        + "affiliated with or endorsed by Rockstar Games, Take-Two Interactive or Microsoft. "
                        + "It comes without the game. The code was written by Claude, Anthropic's AI.\n\n"
                        + "Built on:\n"
                        + "Table-Tennis-Rockstar-PC by davidptrssvea (MIT)\n"
                        + "ReXGlue SDK by Tom Clay, with parts of Xenia (BSD-3-Clause)\n"
                        + "MCLA Android port by gabrielbskk (GPL-3.0)\n"
                        + "libadrenotools by bylaws (BSD-2-Clause)\n"
                        + "SDL3 (zlib)\n"
                        + "Sunflower Seeds Native (GPL-3.0) and Fisticuffs (Apache-2.0) by henroids\n"
                        + "Fonts: Silkscreen, VT323, Space Grotesk (SIL OFL)\n\n"
                        + "This app is under the GPL-3.0. Source code and licence texts: "
                        + "github.com/henroids/black-mesa-tennis")
                .setPositiveButton("Close", null);
        b.setOnDismissListener(d -> hideSystemBars());
        b.show();
    }

    /** One row: a bulb icon, the title and its value; pressing it runs the action. */
    private void settingRow(LinearLayout card, int icon, String title, String value, Runnable action) {
        LinearLayout r = row();
        r.setPadding(dp(9), dp(7), dp(9), dp(7));
        r.setMinimumHeight(dp(54));
        r.setId(View.generateViewId());
        r.addView(Board.tile(this, icon), new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), 0, dp(8), 0);
        words.addView(Board.text(this, title, 15, Board.TEXT, 600));
        TextView v = Board.text(this, value, 13, Board.LABEL, 400);
        v.setMaxLines(2);
        v.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        words.addView(v);
        r.addView(words, new LinearLayout.LayoutParams(0, -2, 1f));
        Board.press(r, x -> action.run());
        card.addView(r);
        rowViews.add(r);
    }

    // ------------------------------------------------------------------ values

    private void changed() {
        settings.save(this);
        refresh();
    }

    /** Shows the current values on whatever page is up. */
    private void refresh() {
        if (home != null) {
            File iso = GameFiles.findIso(this);
            boolean pack = GamePack.usable(this);
            discLine.setText(isoProgress != null ? isoProgress
                    : iso == null ? "No disc yet. Choose your own Table Tennis ISO."
                    : pack ? "Disc ready · " + size(iso) : "Game pack: " + packLine());
            play.setText(isoProgress != null ? "Copying" : iso == null ? "Choose disc" : pack ? "Play" : "Choose pack");
            updateButton.setVisibility(update != null ? View.VISIBLE : View.GONE);
            if (update != null) {
                updateButton.setText(updateProgress != null ? updateProgress : "Update to build " + update.build);
            }
            resolutionCell.set(RESOLUTIONS[settings.resolution].toUpperCase(Locale.ROOT));
            aaCell.set(AA[settings.aa].toUpperCase(Locale.ROOT));
            driverCell.set(shortDriver(driver));
            fpsCell.set(settings.showFps ? "ON" : "OFF");
        }
        if (pane != null) fillSection();
        updateClock();
        if (titleCard != null) titleCard.update();
    }

    private void updateClock() {
        if (clock == null) return;
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        int level = bm == null ? -1 : bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        clock.setText(DateFormat.getTimeFormat(this).format(new Date()) + (level > 0 ? "  " + level + "%" : ""));
    }

    private void loadDrivers() {
        driverIds = new ArrayList<>();
        driverIds.add(DriverManager.SYSTEM);
        driverIds.addAll(DriverManager.installed(this));
        driver = DriverManager.selected(this);
        if (!driverIds.contains(driver)) driver = DriverManager.SYSTEM;
    }

    private static String driverLabel(String id) {
        return DriverManager.SYSTEM.equals(id) ? "System" : id;
    }

    /** A driver's name for the small box: its version ("V39") when it has one. */
    private static String shortDriver(String id) {
        if (DriverManager.SYSTEM.equals(id)) return "SYSTEM";
        Matcher m = Pattern.compile("[vVtT]\\d+(\\.\\d+)*").matcher(id);
        String s = id;
        while (m.find()) s = m.group();
        s = s.toUpperCase(Locale.ROOT);
        return s.length() > 8 ? s.substring(0, 8) : s;
    }

    private static String onOff(boolean on) { return on ? "On" : "Off"; }

    private static String size(File f) { return String.format(Locale.ROOT, "%.2f GB", f.length() / 1e9); }

    // ------------------------------------------------------------------ input

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (event.getRepeatCount() > 0) return super.onKeyDown(keyCode, event);
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_A: {
                View f = getCurrentFocus();
                if (f != null && f.isClickable()) f.performClick();
                else if (home != null) playOrChoose();
                return true;
            }
            case KeyEvent.KEYCODE_BUTTON_START:
                if (home != null) playOrChoose();
                return true;
            case KeyEvent.KEYCODE_BUTTON_B:
                goBack();
                return true;
            case KeyEvent.KEYCODE_BUTTON_L1:
            case KeyEvent.KEYCODE_BUTTON_R1:
                if (pane != null) {
                    int step = keyCode == KeyEvent.KEYCODE_BUTTON_R1 ? 1 : SECTIONS.length - 1;
                    showSection((section + step) % SECTIONS.length);
                    entries.get(section).requestFocus();
                }
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override public void onBackPressed() { goBack(); }

    private void goBack() {
        if (home == null) showHome(true); else finish();
    }

    // ------------------------------------------------------------------ actions

    private void launch() {
        try {
            GameFiles.prepareFolders(this);
            GameFiles.installMenu(this);
        } catch (Exception e) {
            say("Couldn't prepare game files: " + e.getMessage());
            return;
        }
        startActivity(new Intent(this, GameActivity.class));
    }

    private void pick(int request) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, request);
    }

    private void exportLogs() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, "tt-android-logs.zip");
        startActivityForResult(intent, REQUEST_LOGS);
    }

    /** The GitHub key for sending logs: paste, send now, turn off. */
    private void logKeyDialog() {
        boolean on = LogUpload.toGitHub(this);
        EditText key = new EditText(this);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setHint(on ? "Key saved. Paste a new one to replace it." : "github_pat_…");
        FrameLayout box = new FrameLayout(this);
        box.setPadding(dp(20), 0, dp(20), 0);
        box.addView(key);
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("GitHub key for logs")
                .setMessage("Send logs puts them in the private repository " + LogUpload.REPO
                        + ", only when you press it. Paste a fine-grained key that can write only that repository.")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String k = key.getText().toString().trim();
                    if (!k.isEmpty()) LogUpload.setKey(this, k);
                    refresh();
                })
                .setNegativeButton("Cancel", null);
        if (on) b.setNeutralButton("Remove", (d, w) -> { LogUpload.setKey(this, ""); refresh(); });
        b.setOnDismissListener(d -> hideSystemBars());
        b.show();
    }

    private void removeDriver() {
        String current = driver;
        DriverManager.delete(this, current);
        try { DriverManager.select(this, DriverManager.SYSTEM); } catch (Exception ignored) { }
        loadDrivers();
        say("Removed " + current + ".");
        refresh();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQUEST_ISO) importIso(uri);
        else if (requestCode == REQUEST_PACK) importPack(uri);
        else if (requestCode == REQUEST_DRIVER) importDriver(uri);
        else if (requestCode == REQUEST_LOGS) {
            say("Saving logs…");
            new Thread(() -> {
                String result = LogExporter.export(this, uri);
                runOnUiThread(() -> say(result));
            }, "tt-log-export").start();
        }
    }

    private void importIso(Uri uri) {
        setBusy(true);
        isoProgress = "Copying 0%";
        say("Copying the disc into the app. Keep the screen on.");
        refresh();
        new Thread(() -> {
            String result;
            try {
                File iso = GameFiles.importIso(this, uri, (copied, total) -> runOnUiThread(() -> {
                    isoProgress = total > 0
                            ? String.format(Locale.ROOT, "Copying %d%%", copied * 100 / total)
                            : String.format(Locale.ROOT, "Copying %.1f GB", copied / 1e9);
                    refresh();
                }));
                result = "Disc ready: " + iso.getName() + ".";
            } catch (Exception e) {
                result = "Disc import failed: " + e.getMessage();
            }
            final String done = result;
            runOnUiThread(() -> {
                isoProgress = null;
                setBusy(false);
                say(done);
                refresh();
            });
        }, "tt-iso-import").start();
    }

    private void importPack(Uri uri) {
        setBusy(true);
        say("Adding the game pack…");
        new Thread(() -> {
            String result;
            try {
                GamePack.install(this, uri);
                result = "Game pack ready: build " + GamePack.build(this) + ".";
            } catch (Exception e) {
                result = "Game pack not added: " + e.getMessage();
            }
            final String done = result;
            runOnUiThread(() -> {
                setBusy(false);
                say(done);
                refresh();
            });
        }, "tt-pack-import").start();
    }

    /** asked: the player pressed the button, so say what came of it either way. */
    private void checkForUpdate(boolean asked) {
        if (asked) say("Checking for updates…");
        new Thread(() -> {
            Updater.Release found = null;
            String result = "";
            try {
                found = Updater.onGitHub(BuildConfig.BUILD);
                if (found == null) result = "This is the newest build.";
            } catch (Exception e) {
                result = "Couldn't check for updates: " + e.getMessage() + ".";
                PcShare pc = PcShare.find();  // the backup, when GitHub can't be reached
                if (pc != null) {
                    try {
                        found = Updater.onPc(pc, BuildConfig.BUILD);
                        if (found == null) result = "GitHub can't be reached, and your PC has nothing newer.";
                    } catch (IOException ignored) { }  // GitHub's error is the one to show
                }
            }
            final Updater.Release release = found;
            final String done = result;
            runOnUiThread(() -> {
                update = release;
                if (asked) say(release != null ? "Build " + release.build + " is ready to install." : done);
                if (!isDestroyed() && !busy) refresh();
            });
        }, "tt-update-check").start();
    }

    private void installUpdate() {
        final Updater.Release release = update;
        if (release == null || busy) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            say("Allow Table Tennis to install apps, come back and press Update again.");
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        boolean needsPack = !release.packAbi.isEmpty() && !release.packAbi.equals(GamePack.abi(this));
        AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Update to build " + release.build)
                .setMessage((needsPack ? "This one needs a new game pack: build it on your PC first.\n\n" : "")
                        + (release.notes.isEmpty() ? "" : release.notes + "\n\n")
                        + "Android closes the app to install it. Your disc, saves and settings stay.")
                .setPositiveButton("Update", (d, w) -> startUpdate(release))
                .setNegativeButton("Later", null);
        b.setOnDismissListener(d -> hideSystemBars());
        b.show();
    }

    private void startUpdate(Updater.Release release) {
        setBusy(true);
        updateProgress = "Downloading 0%";
        refresh();
        new Thread(() -> {
            try {
                File apk = Updater.download(this, release, percent -> runOnUiThread(() -> {
                    updateProgress = percent < 100 ? "Downloading " + percent + "%" : "Installing";
                    refresh();
                }));
                Updater.install(this, apk, this::updateEnded);
            } catch (Exception e) {
                updateEnded("Update failed: " + e.getMessage());
            }
        }, "tt-update").start();
    }

    private void updateEnded(String result) {
        runOnUiThread(() -> {
            updateProgress = null;
            setBusy(false);
            say(result);
            refresh();
        });
    }

    private void importDriver(Uri uri) {
        String name = displayName(uri);
        setBusy(true);
        say("Importing " + name + "…");
        new Thread(() -> {
            String result;
            try {
                String id = DriverManager.importDriver(this, uri, name);
                DriverManager.select(this, id);
                result = "Driver " + id + " imported and selected.";
            } catch (Exception e) {
                result = "Driver import failed: " + e.getMessage();
            }
            final String done = result;
            runOnUiThread(() -> {
                setBusy(false);
                loadDrivers();
                say(done);
                refresh();
            });
        }, "tt-driver-import").start();
    }

    private void setBusy(boolean value) {
        busy = value;
        if (value) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private String displayName(Uri uri) {
        try (android.database.Cursor c = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) { }
        String last = uri.getLastPathSegment();
        return last == null ? "driver" : last;
    }

    /** Closes the launcher and any game process left in the background. */
    private void quitApp() {
        android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
        if (am != null && am.getRunningAppProcesses() != null) {
            for (android.app.ActivityManager.RunningAppProcessInfo p : am.getRunningAppProcesses()) {
                if (p.processName != null && p.processName.endsWith(":game")) {
                    new File(DriverManager.root(this), "custom-driver-starting").delete();
                    android.os.Process.killProcess(p.pid);
                }
            }
        }
        if (titleCard != null) { titleCard.dismiss(); titleCard = null; }
        finishAndRemoveTask();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    /** Bump only when a build changes how shaders are translated; any other update keeps the
     *  compiled shader cache, so menus don't stutter again after every new build. */
    private static final String SHADER_CACHE_VERSION = "tt-36";

    private void clearShaderCacheAfterUpdate() {
        try {
            android.content.SharedPreferences p = getSharedPreferences("tt_install", MODE_PRIVATE);
            if (SHADER_CACHE_VERSION.equals(p.getString("shader_cache_version", ""))) return;
            DriverManager.deleteTree(new File(GameFiles.gameDir(this), "cache"));
            DriverManager.deleteTree(new File(GameFiles.baseDir(this), "xdg"));
            p.edit().putString("shader_cache_version", SHADER_CACHE_VERSION).commit();
        } catch (Exception ignored) { }
    }

    /** A line at the bottom of the screen; it goes away by itself unless something is running. */
    private void say(String text) {
        if (isDestroyed()) return;
        message.setText(text);
        message.setVisibility(View.VISIBLE);
        handler.removeCallbacks(hideMessage);
        if (!busy) handler.postDelayed(hideMessage, MESSAGE_MS);
    }

    // ------------------------------------------------------------------ second screen

    private void showTitleCard() {
        DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        if (dm == null || titleCard != null) return;
        Display[] displays = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION);
        if (displays.length == 0) return;
        try {
            titleCard = new TitleCard(this, displays[0]);
            titleCard.show();
        } catch (RuntimeException e) {
            titleCard = null;  // second screen busy or unavailable
        }
    }

    private final class TitleCard extends Presentation {
        private TextView info;
        TitleCard(Context context, Display display) { super(context, display); }

        @Override protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            Context c = getContext();
            LinearLayout box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(Board.BG);
            TextView title = Board.label(c, "Table Tennis", 20, Board.ON_STRIP);
            title.setBackgroundColor(Board.STRIP);
            title.setPadding(Board.dp(c, 16), Board.dp(c, 12), Board.dp(c, 16), Board.dp(c, 12));
            box.addView(title, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1f);
            int m = Board.dp(c, 24);
            lp.setMargins(m, m, m, m);
            box.addView(Board.image(c, R.drawable.sb_logo), lp);
            info = Board.text(c, "", 16, Board.LABEL, 400);
            info.setGravity(Gravity.CENTER);
            info.setPadding(m, 0, m, m);
            box.addView(info, new LinearLayout.LayoutParams(-1, -2));
            setContentView(box);
            update();
        }

        void update() {
            if (info == null) return;
            File iso = GameFiles.findIso(LauncherActivity.this);
            info.setText((isoProgress != null ? isoProgress : iso == null ? "No disc yet" : "Disc ready")
                    + "  ·  " + driverLabel(driver) + "  ·  " + RESOLUTIONS[settings.resolution]);
        }
    }

    // ------------------------------------------------------------------ helpers

    private void show(View page) {
        pages.removeAllViews();
        int side = Math.max(dp(GUTTER_DP), (getResources().getDisplayMetrics().widthPixels - dp(PAGE_DP)) / 2);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        lp.setMargins(side, 0, side, 0);
        pages.addView(page, lp);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private ScrollView scroll(View content) {
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.setFocusable(false);
        s.setClipToPadding(false);
        s.setPadding(0, dp(16), 0, dp(16));
        s.addView(content, new FrameLayout.LayoutParams(-1, -2));
        return s;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void add(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(topDp);
        parent.addView(v, lp);
    }

    private void hideSystemBars() {
        if (android.os.Build.VERSION.SDK_INT < 30) return;
        WindowInsetsController c = getWindow().getInsetsController();
        if (c != null) {
            c.hide(WindowInsets.Type.systemBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    private int dp(int v) { return Board.dp(this, v); }
}
