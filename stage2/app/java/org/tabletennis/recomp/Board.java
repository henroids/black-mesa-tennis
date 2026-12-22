package org.tabletennis.recomp;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The app's look: a stadium scoreboard. Square panels on near-black, a purple header strip,
 * pixel labels (Silkscreen), dot-matrix values (VT323), text in Space Grotesk, mint for the
 * selection and the main button, amber bulbs for the icons. Taken from the owner's other app,
 * Sunflower Seeds Native (dev.peanuts.ui.Scoreboard, GPL-3.0-or-later).
 */
final class Board {
    static final int STRIP = 0xFF5A59A6, ON_STRIP = 0xFFF4F2FF, BG = 0xFF060805, CELL = 0xFF0B0F09,
            LINE = 0xFF2E3524, TINT = 0xFF141A10, LABEL = 0xFF8A937A, TEXT = 0xFFE6EEC6,
            MINT = 0xFFBFF2CC, LAVENDER = 0xFFD9D4F5, SLATE = 0xFF151A1D, AMBER = 0xFFE9A93F;

    private static Typeface pixel, led, regular, semibold, bold;

    private Board() {}

    static void init(Context c) {
        if (pixel != null) return;
        AssetManager a = c.getApplicationContext().getAssets();
        led = font(a, "fonts/VT323-Regular.ttf");
        regular = grotesk(a, 400);
        semibold = grotesk(a, 600);
        bold = grotesk(a, 700);
        pixel = font(a, "fonts/Silkscreen-Regular.ttf");
    }

    private static Typeface font(AssetManager a, String file) {
        try { return Typeface.createFromAsset(a, file); }
        catch (RuntimeException e) { return Typeface.MONOSPACE; }
    }

    private static Typeface grotesk(AssetManager a, int weight) {
        try {
            Typeface t = new Typeface.Builder(a, "fonts/SpaceGrotesk.ttf")
                    .setFontVariationSettings("'wght' " + weight).build();
            if (t != null) return t;
        } catch (RuntimeException ignored) { }
        return Typeface.create(Typeface.SANS_SERIF, weight, false);
    }

    // ------------------------------------------------------------------ text

    static TextView text(Context c, CharSequence s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(weight >= 700 ? bold : weight >= 600 ? semibold : regular);
        return t;
    }

    /** A label in the pixel font, upper case. */
    static TextView label(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, sp, color, 400);
        t.setTypeface(pixel);
        t.setAllCaps(true);
        t.setLetterSpacing(0.12f);
        return t;
    }

    // ------------------------------------------------------------------ shapes

    static GradientDrawable box(Context c, int fill, int line, int lineDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        if (lineDp > 0) g.setStroke(dp(c, lineDp), line);
        return g;
    }

    static ImageView image(Context c, int res) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    /** A bulb icon on its dark tile. */
    static ImageView tile(Context c, int res) {
        ImageView v = image(c, res);
        v.setBackgroundColor(TINT);
        int p = dp(c, 4);
        v.setPadding(p, p, p, p);
        return v;
    }

    static TextView button(Context c, CharSequence s, View.OnClickListener l) {
        TextView t = label(c, s, 17, BG);
        t.setGravity(Gravity.CENTER);
        t.setBackgroundColor(MINT);
        t.setPadding(dp(c, 26), 0, dp(c, 26), 0);
        t.setMinHeight(dp(c, 52));
        press(t, l);
        return t;
    }

    /** Makes a view a button for touch and for the controller. */
    static void press(View v, View.OnClickListener l) {
        v.setClickable(true);
        v.setFocusable(true);
        v.setDefaultFocusHighlightEnabled(false);  // the frame below marks the focus
        v.setOnClickListener(l);
    }

    /** The controller's focus: a square two-tone frame over a faint mint fill. */
    private static Drawable focusFrame(Context c) {
        GradientDrawable outer = box(c, (MINT & 0x00FFFFFF) | 0x26000000, 0xFFFFFFFF, 3);
        GradientDrawable inner = new GradientDrawable();
        inner.setStroke(dp(c, 2), 0xFF1B1208);
        LayerDrawable d = new LayerDrawable(new Drawable[]{outer, inner});
        int in = dp(c, 3);
        d.setLayerInset(1, in, in, in, in);
        return d;
    }

    /** Keeps the frame on whatever has the focus in this window (not while touching). */
    static void watchFocus(Window w) {
        final View[] lit = new View[1];
        ViewTreeObserver o = w.getDecorView().getViewTreeObserver();
        o.addOnGlobalFocusChangeListener((was, now) -> {
            if (lit[0] != null) lit[0].setForeground(null);
            lit[0] = now == null || now.isInTouchMode() ? null : now;
            if (lit[0] != null) lit[0].setForeground(focusFrame(now.getContext()));
        });
    }

    // ------------------------------------------------------------------ status boxes

    /** One status box: a pixel label over a dot-matrix value; pressing it runs the action. */
    static final class Cell {
        final LinearLayout view;
        private final TextView value;
        private final String name;

        Cell(Context c, String name, int color, View.OnClickListener l) {
            this.name = name;
            view = new LinearLayout(c);
            view.setOrientation(LinearLayout.VERTICAL);
            view.setGravity(Gravity.CENTER);
            view.setBackground(box(c, CELL, LINE, 2));
            view.setPadding(dp(c, 8), dp(c, 12), dp(c, 8), dp(c, 10));
            TextView l1 = label(c, name, 10, LABEL);
            l1.setGravity(Gravity.CENTER);
            l1.setMaxLines(2);
            value = text(c, "", 34, color, 400);
            value.setTypeface(led);
            value.setGravity(Gravity.CENTER);
            value.setSingleLine();
            value.setEllipsize(TextUtils.TruncateAt.END);
            value.setHeight(sp(c, 44));
            view.addView(l1);
            view.addView(value);
            press(view, l);
        }

        void set(String s) {
            value.setText(s);
            value.setTextSize(s.length() <= 6 ? 34 : s.length() == 7 ? 28 : 24);
            view.setContentDescription(name + ": " + s);
        }
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static int sp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                c.getResources().getDisplayMetrics()));
    }
}
