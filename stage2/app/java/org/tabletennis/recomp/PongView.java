package org.tabletennis.recomp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/**
 * The start screen's background: a board of bulbs on which a small Pong plays itself, paddles at
 * the left and right edges. Ported from the owner's canvas Pong (github.com/henroids/not_portfolio,
 * js/script.js): same rules (ball speeds up 5% per hit, the paddle's motion bends the ball, a
 * missed ball scores for the other side and is served again from the centre) and the same 3x5
 * digits, but both paddles are computer players. One game pixel is one bulb. The bulb board is
 * the one of Sunflower Seeds Native (dev.peanuts.ui.BulbBoard).
 *
 * The game is computed on a court standing upright (paddles move along x, the ball flies along
 * y); drawing turns it on its side.
 */
final class PongView extends View {
    // 3x5 digits, row by row (from the original).
    private static final String[] DIGITS = {
            "111101101101111", "010010010010010", "111001111100111", "111001111001111",
            "101101111001001", "111100111001111", "111100111101111", "111001001001001",
            "111101111101111", "111101111001111"};

    private static final int UNLIT = 0xFF141912;
    private static final long FRAME_MS = 33;

    private final Paint unlit = new Paint(), lit = new Paint(Paint.ANTI_ALIAS_FLAG),
            faint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final int cell;  // one bulb, in screen pixels

    // Court in bulbs; positions are centres.
    private float w, h;
    private final float paddleW = 14, paddleH = 2, ball = 2;
    private final float[] paddleX = new float[2], paddleVx = new float[2], aimError = new float[2];
    private float bx, by, vx, vy, serveIn;
    private final int[] score = new int[2];
    private long lastNanos;
    private boolean running;

    PongView(Context context) {
        super(context);
        cell = Math.max(4, Math.round(5 * context.getResources().getDisplayMetrics().density));
        Bitmap bulb = Bitmap.createBitmap(cell, cell, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(UNLIT);
        new Canvas(bulb).drawCircle(cell / 2f, cell / 2f, cell * 0.36f, p);
        unlit.setShader(new BitmapShader(bulb, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        lit.setColor(Board.AMBER);
        lit.setAlpha(190);
        faint.setColor(Board.AMBER);
        faint.setAlpha(60);
        setBackgroundColor(Board.BG);
        setFocusable(false);
    }

    void setRunning(boolean run) {
        if (running == run) return;
        running = run;
        lastNanos = 0;
        if (run) postInvalidateOnAnimation();
    }

    @Override protected void onSizeChanged(int width, int height, int oldW, int oldH) {
        w = height / cell;  // the court lies on its side
        h = width / cell;
        paddleX[0] = paddleX[1] = w / 2;
        reset();
    }

    private void reset() {
        bx = w / 2;
        by = h / 2;
        vx = vy = 0;
        serveIn = 0.8f;
    }

    private void serve() {
        float speed = h * 0.45f;  // court lengths per second, like the original's 250 px/s
        vy = speed * (random.nextBoolean() ? 1 : -1);
        vx = speed * (random.nextFloat() * 1.2f - 0.6f);
        scaleTo(speed);
        aimError[0] = aimError[1] = 0;
    }

    private void scaleTo(float speed) {
        float len = (float) Math.hypot(vx, vy);
        if (len > 0) { vx *= speed / len; vy *= speed / len; }
    }

    private void update(float dt) {
        if (w <= 0) return;
        if (vx == 0 && vy == 0) {
            if ((serveIn -= dt) <= 0) serve();
        } else {
            bx += vx * dt;
            by += vy * dt;
            if ((vx < 0 && bx - ball / 2 < 0) || (vx > 0 && bx + ball / 2 > w)) vx = -vx;
            if (by < -ball || by > h + ball) {
                score[by < 0 ? 1 : 0]++;
                if (score[0] > 99 || score[1] > 99) score[0] = score[1] = 0;
                reset();
            }
        }
        // Computer paddles: follow the ball when it's coming their way (with a small aiming
        // error picked per rally, so they miss now and then), drift to the middle otherwise.
        for (int p = 0; p < 2; p++) {
            boolean coming = p == 0 ? vy < 0 : vy > 0;
            if (coming && aimError[p] == 0) aimError[p] = (random.nextFloat() * 2 - 1) * paddleW * 0.75f;
            if (!coming) aimError[p] = 0;
            float target = coming ? bx + aimError[p] : w / 2;
            float maxSpeed = w * 1.1f;
            float move = Math.max(-maxSpeed * dt, Math.min(maxSpeed * dt, target - paddleX[p]));
            float before = paddleX[p];
            paddleX[p] = Math.max(paddleW / 2, Math.min(w - paddleW / 2, paddleX[p] + move));
            paddleVx[p] = dt > 0 ? (paddleX[p] - before) / dt : 0;
        }
        collide(0, 1 + paddleH / 2, vy < 0);
        collide(1, h - 1 - paddleH / 2, vy > 0);
    }

    private void collide(int p, float py, boolean coming) {
        if (!coming) return;
        if (Math.abs(bx - paddleX[p]) < (paddleW + ball) / 2 && Math.abs(by - py) < (paddleH + ball) / 2) {
            float speed = (float) Math.hypot(vx, vy) * 1.05f;
            vy = -vy;
            vx += paddleVx[p] * 0.2f;
            scaleTo(Math.min(speed, h * 1.6f));
            by = py + (p == 0 ? 1 : -1) * (paddleH + ball) / 2;
        }
    }

    @Override protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        if (running && lastNanos != 0) update(Math.min(0.05f, (now - lastNanos) / 1e9f));
        lastNanos = now;

        c.drawRect(0, 0, getWidth(), getHeight(), unlit);
        // Net: a dashed line down the middle.
        float mid = (float) Math.floor(h / 2);
        for (float x = 0; x < w; x += 4) block(c, faint, x, mid, 2, 1);
        // Scores at the bottom, either side of the net.
        String left = Integer.toString(score[0]);
        digits(c, left, (int) mid - 3 - left.length() * 4, (int) w - 8);
        digits(c, Integer.toString(score[1]), (int) mid + 5, (int) w - 8);
        // Paddles and ball.
        block(c, lit, paddleX[0] - paddleW / 2, 1, paddleW, paddleH);
        block(c, lit, paddleX[1] - paddleW / 2, h - 1 - paddleH, paddleW, paddleH);
        if (vx != 0 || vy != 0 || ((int) (serveIn * 4)) % 2 == 0) {
            block(c, lit, bx - ball / 2, by - ball / 2, ball, ball);
        }
        if (running) postInvalidateDelayed(FRAME_MS);
    }

    private void digits(Canvas c, String s, int column, int row) {
        for (int i = 0; i < s.length(); i++) {
            String bits = DIGITS[s.charAt(i) - '0'];
            for (int k = 0; k < 15; k++) {
                if (bits.charAt(k) == '1') bulb(c, faint, column + i * 4 + k % 3, row + k / 3);
            }
        }
    }

    /** Lights a block of the court; x is the court's paddle axis, so it goes down the screen. */
    private void block(Canvas c, Paint paint, float x, float y, float bw, float bh) {
        int row = Math.round(x), column = Math.round(y);
        for (int i = 0; i < Math.round(bw); i++) {
            for (int k = 0; k < Math.round(bh); k++) bulb(c, paint, column + k, row + i);
        }
    }

    private void bulb(Canvas c, Paint paint, int column, int row) {
        c.drawCircle((column + 0.5f) * cell, (row + 0.5f) * cell, cell * 0.36f, paint);
    }
}
