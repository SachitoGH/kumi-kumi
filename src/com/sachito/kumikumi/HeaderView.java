package com.sachito.kumikumi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

import java.util.Random;
import java.util.function.IntConsumer;

/**
 * The name or the clock, under the six tiles, thrown about anew with each card. Their colours mix as they cross.
 * Hints and solutions take their tiles from here, see CardView.
 */
final class HeaderView extends View {
    private static final PathInterpolator EASE = new PathInterpolator(.45f, 0, .1f, 1);
    private static final int ALL = Puzzle.TILES.length;
    private static final float ROOM = 19; // the table, in cells: six tiles are 12
    private static final float LATE = .05f; // each tile sets off a little after the one before

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final float dp;
    private String title, aside;
    private float size;
    /** Where the tiles come from and go to, see Scatter. */
    private float[][] start, end;
    private ValueAnimator way;
    private float moved = 1;
    /** Tiles that are on the card. */
    private final boolean[] taken = new boolean[ALL];
    private boolean marks;
    private IntConsumer onTile;
    private int touching = -1;
    private Tiles tiles;
    private float cell, wide, high;

    HeaderView(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        text.setTypeface(getResources().getFont(R.font.krona_one));
        text.setColor(Ink.LINE);
        say(c.getString(R.string.app_name), "");
        setAccessibilityHeading(true);
    }

    /** The title, and a few words on the right. */
    void say(String words, String more) {
        if (words.equals(title) && more.equals(aside)) return;
        title = words;
        aside = more;
        setContentDescription(more.isEmpty() ? words : words + " " + more);
        invalidate();
    }

    /** Runs with the tile that was touched. */
    void setOnTile(IntConsumer c) {
        onTile = c;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) touching = tileAt(e.getX(), e.getY());
        else if (action == MotionEvent.ACTION_UP && touching >= 0 && !taken[touching] && onTile != null) onTile.accept(touching);
        return touching >= 0;
    }

    /** The tile under a finger, the one whose half is closest if several are, or -1. */
    private int tileAt(float x, float y) {
        int tile = -1;
        double closest = Double.MAX_VALUE;
        for (int i = 0; end != null && i < ALL; i++) {
            if (taken[i]) continue;
            float[] p = pose(i);
            double r = Math.toRadians(p[2]), dx = (x - p[0]) / cell, dy = (y - p[1]) / cell;
            double along = Math.abs(dx * Math.cos(r) + dy * Math.sin(r)), off = Math.abs(dy * Math.cos(r) - dx * Math.sin(r));
            if (along > 1.1 || off > .6) continue; // a little more than the tile
            double far = Math.hypot(along - .5, off);
            if (far >= closest) continue;
            closest = far;
            tile = i;
        }
        return tile;
    }

    void setMarks(boolean on) {
        marks = on;
        invalidate();
    }

    /** A tile leaves for the card, or is back. */
    void take(int tile, boolean gone) {
        if (taken[tile] == gone) return;
        taken[tile] = gone;
        invalidate();
    }

    /** Where a tile lies, or would: middle, angle and size of its cells. Null before the page is laid out. */
    float[] pose(int tile) {
        if (end == null) return null;
        float[] p = at(tile);
        return new float[]{10 * dp + cell * p[Scatter.X], cell * p[Scatter.Y], p[Scatter.ANGLE], cell};
    }

    void shuffle() {
        if (end == null) return; // not laid out yet
        float[][] from = new float[ALL][];
        for (int i = 0; i < ALL; i++) from[i] = at(i); // from where they are, if they are still on their way
        start = from;
        end = Scatter.next(random, wide, high, start);
        for (int i = 0; i < ALL; i++) // the short way round
            end[i][Scatter.ANGLE] = start[i][Scatter.ANGLE] + (float) Math.IEEEremainder(end[i][Scatter.ANGLE] - start[i][Scatter.ANGLE], 360);
        if (way != null) way.cancel();
        moved = 0;
        ValueAnimator a = ValueAnimator.ofFloat(0, 1).setDuration(1700);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(v -> {
            moved = (float) v.getAnimatedValue();
            invalidate();
        });
        way = a;
        a.start();
    }

    private float[] at(int tile) {
        float p = Math.max(0, Math.min(1, (moved - LATE * tile) / (1 - LATE * (ALL - 1))));
        p = EASE.getInterpolation(p);
        float[] out = new float[3];
        for (int k = 0; k < 3; k++) out[k] = start[tile][k] + (end[tile][k] - start[tile][k]) * p;
        return out;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        size = Math.min(30 * dp, h * .2f);
        float room = h - 24 * dp - size, side = 10 * dp;
        cell = (float) Math.min(Math.sqrt((w - 2 * side) * room / ROOM), room / 2.1f);
        wide = (w - 2 * side) / cell;
        high = room / cell;
        tiles = new Tiles(1.3f * dp);
        if (way != null) way.cancel();
        moved = 1;
        start = end = Scatter.next(random, wide, high, null);
    }

    @Override protected void onDraw(Canvas canvas) {
        tiles.clear();
        for (int i = 0; i < ALL; i++) {
            if (taken[i]) continue;
            float[] p = pose(i);
            tiles.add(cell, p[0], p[1], p[2], Puzzle.TILES[i][0], Puzzle.TILES[i][1]);
        }
        tiles.draw(canvas, marks);
        float side = 24 * dp, y = getHeight() - 16 * dp;
        text.setTextSize(size);
        if (!aside.isEmpty()) { // both on one line, smaller if they must
            float wide = text.measureText(title) + .6f * text.measureText(aside) + .7f * size;
            float fit = Math.min(1, (getWidth() - 2 * side) / wide);
            text.setTextSize(.6f * size * fit);
            text.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(aside, getWidth() - side, y, text);
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(size * fit);
        }
        canvas.drawText(title, side, y, text);
    }
}
