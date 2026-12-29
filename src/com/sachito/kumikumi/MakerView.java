package com.sachito.kumikumi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The six tiles over a grid. Drag one onto the grid, or touch it to lay it; touch a laid one to turn it, drag it off to take
 * it back.
 */
final class MakerView extends View {
    private static final int ALL = Board.ALL, SIDE = Board.SIDE;
    private static final float SETTLE = 70; // ms: how fast a tile goes where it should

    Board board = new Board();

    private final Runnable changed;
    private final Sounds sounds;
    private final float dp;
    private final int slop;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line, text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Tiles tiles;
    private final String title, hint;
    private boolean marks;
    /** Once the six tiles are laid: what the card is like. */
    private String about;
    /** Where each tile rests, and where it is now, as middle, angle, cell. */
    private final float[][] rest = new float[ALL][], now = new float[ALL][];
    /** Laid last is on top, and is the one a finger takes. */
    private final List<Integer> order = new ArrayList<>();
    private float side, cell, x0, y0, small;
    private long before;
    private int held = -1, quarter;
    private boolean dragged;
    private float downX, downY, fingerX, fingerY;

    MakerView(Context c, Sounds sounds, Runnable changed) {
        super(c);
        this.sounds = sounds;
        this.changed = changed;
        dp = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        line = Ink.line(1.4f * dp);
        tiles = new Tiles(1.4f * dp);
        text.setTypeface(getResources().getFont(R.font.krona_one));
        text.setColor(Ink.LINE);
        title = c.getString(R.string.your_card);
        hint = c.getString(R.string.make_hint);
        setContentDescription(title + ". " + hint);
        for (int i = 0; i < ALL; i++) order.add(i);
    }

    void start(boolean marks) {
        this.marks = marks;
        board = new Board();
        held = -1;
        Arrays.fill(now, null);
        tidy();
        tell();
        invalidate();
    }

    private void tell() {
        about = board.full() ? PaintPane.about(getContext(), board.card()) : null;
        changed.run();
    }

    /** Every tile goes back. */
    void clear() {
        Arrays.fill(board.at, null);
        tidy();
        tell();
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        side = Math.min(w - 48 * dp, h * .62f);
        cell = (float) Math.floor(side * .94f / SIDE);
        x0 = Math.round((w - cell * SIDE) / 2);
        y0 = Math.round(h - 40 * dp - side + (side - cell * SIDE) / 2);
        tidy();
    }

    private float titleY() {
        return y0 - (side - cell * SIDE) / 2 - 16 * dp;
    }

    /** The tiles rest in two tidy rows: one colour above, two below. */
    private void tidy() {
        if (side == 0) return;
        float w = getWidth() - 48 * dp, h = titleY() - 34 * dp, gap = .25f;
        small = Math.min(w / (6 + 2 * gap), h / (2 + gap));
        float left = (getWidth() - small * (6 + 2 * gap)) / 2, top = 6 * dp + (h - small * (2 + gap)) / 2;
        for (int i = 0; i < ALL; i++)
            rest[i] = new float[]{left + small * (1 + i % 3 * (2 + gap)), top + small * (.5f + i / 3 * (1 + gap)), 0, small};
    }

    // ---- Where the tiles go ----

    private float[] goal(int i) {
        if (i == held && dragged) return new float[]{fingerX, fingerY - .55f * cell, 90 * quarter, cell}; // above the finger, to be seen
        int[] at = board.at[i];
        if (at == null) return rest[i].clone();
        return new float[]{x0 + cell * (at[0] % SIDE + at[1] % SIDE + 1) / 2, y0 + cell * (at[0] / SIDE + at[1] / SIDE + 1) / 2,
            90 * Board.quarter(at), cell};
    }

    /** Moves every tile a little closer to its goal. True while one is still on its way. */
    private boolean settle() {
        long time = SystemClock.uptimeMillis();
        float p = before == 0 ? .2f : 1 - (float) Math.exp(-Math.min(64, time - before) / SETTLE);
        boolean moving = false;
        for (int i = 0; i < ALL; i++) {
            float[] to = goal(i);
            if (now[i] == null) {
                now[i] = to;
                continue;
            }
            float turn = (float) Math.IEEEremainder(to[2] - now[i][2], Puzzle.TILES[i][0] == Puzzle.TILES[i][1] ? 180 : 360);
            if (Math.abs(to[0] - now[i][0]) + Math.abs(to[1] - now[i][1]) < .5f && Math.abs(turn) < .3f && Math.abs(to[3] - now[i][3]) < .3f) {
                now[i] = to;
                continue;
            }
            moving = true;
            for (int k = 0; k < 4; k++) now[i][k] += (k == 2 ? turn : to[k] - now[i][k]) * p;
        }
        before = moving ? time : 0;
        return moving;
    }

    /** Where the held tile would land, or null. */
    private int[] landing() {
        return board.near(held, (fingerX - x0) / cell, (fingerY - y0) / cell - .55f, quarter);
    }

    // ---- Touch ----

    @Override public boolean onTouchEvent(MotionEvent e) {
        fingerX = e.getX();
        fingerY = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                held = tileAt(fingerX, fingerY);
                if (held < 0) return false;
                downX = fingerX;
                downY = fingerY;
                dragged = false;
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            case MotionEvent.ACTION_MOVE -> {
                if (held < 0 || !dragged && Math.hypot(fingerX - downX, fingerY - downY) < slop) return true;
                if (!dragged) {
                    dragged = true;
                    quarter = Math.floorMod(Math.round(now[held][2] / 90), 4);
                    top(held);
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                }
            }
            case MotionEvent.ACTION_UP -> {
                if (held < 0) return true;
                if (dragged) drop();
                else touched();
                held = -1;
                tell();
            }
            case MotionEvent.ACTION_CANCEL -> held = -1;
            default -> { }
        }
        invalidate();
        return true;
    }

    private void drop() {
        int[] at = landing();
        boolean onCard = fingerX > x0 && fingerX < x0 + cell * SIDE && fingerY > y0 && fingerY < y0 + cell * SIDE;
        if (at == null && onCard) return; // no room there: back where it was
        board.at[held] = at;
        if (at != null) landed();
    }

    private void touched() {
        if (board.at[held] == null) {
            board.lay(held);
            top(held);
            landed();
            return;
        }
        int at = (int) ((downY - y0) / cell) * SIDE + (int) ((downX - x0) / cell);
        if (board.turn(held, at)) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        else performHapticFeedback(HapticFeedbackConstants.REJECT);
        top(held);
    }

    private void landed() {
        int n = 0;
        for (int[] t : board.at) if (t != null) n++;
        sounds.tile(n - 1);
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    private void top(int tile) {
        order.remove((Integer) tile);
        order.add(tile);
    }

    private int tileAt(float x, float y) {
        for (int k = ALL - 1; k >= 0; k--) { // on the card, the top one
            int i = order.get(k);
            int[] at = board.at[i];
            if (at == null) continue;
            for (int c : at) {
                float l = x0 + c % SIDE * cell, t = y0 + c / SIDE * cell;
                if (x >= l && x < l + cell && y >= t && y < t + cell) return i;
            }
        }
        int tile = -1;
        double closest = .75 * small;
        for (int i = 0; i < ALL; i++) {
            if (board.at[i] != null || now[i] == null) continue;
            double r = Math.toRadians(now[i][2]);
            for (int half = -1; half <= 1; half += 2) {
                double far = Math.hypot(x - now[i][0] - half * Math.cos(r) * small / 2, y - now[i][1] - half * Math.sin(r) * small / 2);
                if (far >= closest) continue;
                closest = far;
                tile = i;
            }
        }
        return tile;
    }

    // ---- Drawing ----

    @Override protected void onDraw(Canvas canvas) {
        if (side == 0) return;
        boolean moving = settle();
        float l = (getWidth() - side) / 2, t = y0 - (side - cell * SIDE) / 2, round = 12 * dp;
        fill.setColor(Ink.PAPER);
        canvas.drawRoundRect(l, t, l + side, t + side, round, round, fill);
        canvas.drawRoundRect(l, t, l + side, t + side, round, round, line);
        int[] land = held >= 0 && dragged ? landing() : null;
        for (int i = 0; i < SIDE * SIDE; i++) {
            boolean here = land != null && (land[0] == i || land[1] == i);
            Ink.octagon(path, x0 + (i % SIDE + .5f) * cell, y0 + (i / SIDE + .5f) * cell, cell * (here ? .43f : .1f));
            fill.setColor(here ? Ink.mix(Ink.PAPER, Ink.of(Puzzle.TILES[held][land[0] == i ? 0 : 1]), .3f) : DOT);
            canvas.drawPath(path, fill);
        }
        text.setTextSize(Math.min(26 * dp, side * .09f));
        canvas.drawText(title, 24 * dp, titleY(), text);
        text.setTextSize(12 * dp);
        String below = about == null ? hint : about;
        text.setTextSize(12 * dp * Math.min(1, (getWidth() - 48 * dp) / text.measureText(below)));
        canvas.drawText(below, 24 * dp, t + side + 24 * dp, text);
        tiles.clear();
        for (int i : order) tiles.add(now[i][3], now[i][0], now[i][1], now[i][2], Puzzle.TILES[i][0], Puzzle.TILES[i][1]);
        tiles.draw(canvas, marks);
        if (moving) postInvalidateOnAnimation();
    }

    static final int DOT = 0xFFE3E6EA;
}
