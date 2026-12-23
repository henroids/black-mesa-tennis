package org.tabletennis.recomp;

import android.content.Context;
import android.net.Uri;

import org.libsdl.app.BuildConfig;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * The game pack: the code recompiled from the player's own disc (libmain.so) and the offline
 * menu (flash.rpf), made on his computer by stage 2. The app is published without them, so the
 * pack is chosen once and kept in private storage, where app updates leave it alone. pack.txt
 * says what it was made against: "abi" has to be the app's, or the engine and the game's code
 * would disagree; "source" only differs when a newer pack could be built.
 * After Fisticuffs (henroids/fisticuffs, Apache-2.0).
 */
final class GamePack {
    static final String FILE_NAME = "TableTennis-game.zip";
    private static final String LIBRARY = "libmain.so", MENU = "flash.rpf", INFO = "pack.txt";
    private static final long MAX_BYTES = 1L << 30;

    enum State { MISSING, INCOMPATIBLE, OLD, CURRENT }

    private GamePack() {}

    private static File folder(Context c) { return new File(c.getFilesDir(), "game_pack"); }

    static File library(Context c) { return new File(folder(c), LIBRARY); }

    static File menu(Context c) { return new File(folder(c), MENU); }

    static State state(Context c) {
        Properties info = info(folder(c));
        if (info == null || !library(c).isFile() || !menu(c).isFile()) return State.MISSING;
        if (!BuildConfig.PACK_ABI.equals(info.getProperty("abi"))) return State.INCOMPATIBLE;
        return BuildConfig.PACK_SOURCE.equals(info.getProperty("source")) ? State.CURRENT : State.OLD;
    }

    static boolean usable(Context c) {
        State s = state(c);
        return s == State.CURRENT || s == State.OLD;
    }

    /** The build the pack was made with, or "none". */
    static String build(Context c) {
        Properties info = info(folder(c));
        return info == null ? "none" : info.getProperty("build", "?");
    }

    static String abi(Context c) {
        Properties info = info(folder(c));
        return info == null ? "" : info.getProperty("abi", "");
    }

    static void install(Context c, Uri uri) throws IOException {
        File staging = new File(c.getFilesDir(), "game_pack.new");
        DriverManager.deleteTree(staging);
        if (!staging.mkdirs()) throw new IOException("Cannot create " + staging);
        try {
            try (InputStream raw = c.getContentResolver().openInputStream(uri)) {
                if (raw == null) throw new IOException("Cannot open the selected file");
                unpack(raw, staging);
            }
            Properties info = info(staging);
            File library = new File(staging, LIBRARY);
            if (info == null || !isArm64Library(library) || !new File(staging, MENU).isFile()) {
                throw new IOException("that isn't a game pack. Choose " + FILE_NAME
                        + ", which the build on your PC puts in Downloads.");
            }
            if (!BuildConfig.PACK_ABI.equals(info.getProperty("abi"))) {
                throw new IOException("this pack (build " + info.getProperty("build", "?")
                        + ") doesn't fit this version of the app. Update the app and build the pack again.");
            }
            library.setReadOnly();
            DriverManager.deleteTree(folder(c));
            if (!staging.renameTo(folder(c))) throw new IOException("Could not install the game pack");
        } finally {
            DriverManager.deleteTree(staging);
        }
    }

    private static void unpack(InputStream raw, File staging) throws IOException {
        long total = 0;
        byte[] buffer = new byte[1 << 16];
        try (ZipInputStream in = new ZipInputStream(raw)) {
            for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
                String name = entry.getName();  // only these names, so nothing lands anywhere else
                if (!name.equals(LIBRARY) && !name.equals(MENU) && !name.equals(INFO)) continue;
                try (FileOutputStream out = new FileOutputStream(new File(staging, name))) {
                    for (int n; (n = in.read(buffer)) > 0; ) {
                        total += n;
                        if (total > MAX_BYTES) throw new IOException("that isn't a game pack (too large)");
                        out.write(buffer, 0, n);
                    }
                }
            }
        }
    }

    /** An ELF file for machine 183, AArch64. */
    private static boolean isArm64Library(File file) throws IOException {
        if (file.length() < 20) return false;
        byte[] head = new byte[20];
        try (java.io.DataInputStream in = new java.io.DataInputStream(new FileInputStream(file))) {
            in.readFully(head);
        }
        return head[0] == 0x7f && head[1] == 'E' && head[2] == 'L' && head[3] == 'F'
                && (head[18] & 0xff) == 183 && head[19] == 0;
    }

    private static Properties info(File folder) {
        File file = new File(folder, INFO);
        if (!file.isFile()) return null;
        Properties info = new Properties();
        try (InputStream in = new FileInputStream(file)) {
            info.load(in);
            return info;
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }
}
