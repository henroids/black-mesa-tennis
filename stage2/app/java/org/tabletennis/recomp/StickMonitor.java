package org.tabletennis.recomp;

import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Writes logs/controller.txt: for each controller, every axis Android reports (its stated range)
 * and how far it really moved this session. The native log's "tt-pad" lines (D6) show what the
 * game was given, so the two together tell a stick that doesn't travel far enough from one that
 * is lost on the way to the game. Performance log only.
 */
final class StickMonitor {
    private final File file;
    private final Map<String, float[]> seen = new LinkedHashMap<>();  // "device axis" -> min, max
    private final Map<Integer, InputDevice> devices = new LinkedHashMap<>();

    StickMonitor(File file) { this.file = file; }

    void see(MotionEvent e) {
        if ((e.getSource() & InputDevice.SOURCE_CLASS_JOYSTICK) == 0) return;
        InputDevice d = devices.get(e.getDeviceId());
        if (d == null) {
            d = e.getDevice();
            if (d == null) return;
            devices.put(e.getDeviceId(), d);
        }
        for (InputDevice.MotionRange r : d.getMotionRanges()) {
            float v = e.getAxisValue(r.getAxis());
            float[] m = seen.get(e.getDeviceId() + " " + r.getAxis());
            if (m == null) seen.put(e.getDeviceId() + " " + r.getAxis(), new float[]{v, v});
            else { m[0] = Math.min(m[0], v); m[1] = Math.max(m[1], v); }
        }
    }

    void save() {
        StringBuilder s = new StringBuilder();
        for (Map.Entry<Integer, InputDevice> d : devices.entrySet()) {
            InputDevice i = d.getValue();
            s.append(String.format(Locale.ROOT, "%s (device %d, vendor %04x, product %04x)\n",
                    i.getName(), d.getKey(), i.getVendorId(), i.getProductId()));
            for (InputDevice.MotionRange r : i.getMotionRanges()) {
                float[] m = seen.get(d.getKey() + " " + r.getAxis());
                s.append(String.format(Locale.ROOT, "  %-18s states %.2f to %.2f, flat %.3f, source %x",
                        MotionEvent.axisToString(r.getAxis()), r.getMin(), r.getMax(), r.getFlat(), r.getSource()));
                if (m != null) s.append(String.format(Locale.ROOT, "; moved %.2f to %.2f", m[0], m[1]));
                s.append('\n');
            }
        }
        if (s.length() == 0) s.append("No controller stick was moved.\n");
        try (FileWriter w = new FileWriter(file)) { w.write(s.toString()); }
        catch (IOException e) { Log.w("TableTennis", "could not write controller.txt", e); }
    }
}
