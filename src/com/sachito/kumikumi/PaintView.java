package com.sachito.kumikumi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

import java.util.Arrays;

/** The card being painted. A small octagon shows each bare square that can still take the chosen colour. */
final class PaintView extends View {
    static final int BARE = 0xFFDDE1E6;
    /** Not part of the card. */
    private static final int OUT = -1;

    /** Colour of each square of the grid, 0 if it has none yet, or OUT. */
    int w, h;
    int[] grid = {};
    /** The player draws the shape as well. */
    boolean free;
    int brush = Puzzle.C;
    boolean marks;
    /** For each square of the grid the colours it can still take, or null while they are counted. */
    int[] can;

    private final Runnable changed;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line, mark = Ink.line(1);
    private final Path path = new Path();
    private final float dp;
    private float side, cell, x0, y0;
    /** What the finger is doing: the value it gives to the squares it meets. */
    private int stroke, last = -1;

    PaintView(Context c, Runnable changed) {
        super(c);
        this.changed = changed;
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.4f * dp);
    }

    /** A bare card of a shape, or an empty grid if it is null. */
    void start(Shape shape) {
        free = shape == null;
        w = free ? Board.SIDE : shape.w;
        h = free ? Board.SIDE : shape.h;
        grid = new int[w * h];
        Arrays.fill(grid, OUT);
        if (!free) for (int i = 0; i < shape.n; i++) grid[shape.y[i] * w + shape.x[i]] = 0;
        can = null;
        place();
    }

    /** The shape on the grid, or null if there is nothing. */
    Shape shape() {
        int left = w, right = -1, top = h, bottom = -1;
        for (int i = 0; i < grid.length; i++) {
            if (grid[i] == OUT) continue;
            left = Math.min(left, i % w);
            right = Math.max(right, i % w);
            top = Math.min(top, i / w);
            bottom = Math.max(bottom, i / w);
        }
        if (right < 0) return null;
        String[] rows = new String[bottom - top + 1];
        for (int r = 0; r < rows.length; r++) {
            StringBuilder s = new StringBuilder();
            for (int c = left; c <= right; c++) s.append(grid[(top + r) * w + c] == OUT ? '.' : '#');
            rows[r] = s.toString();
        }
        return new Shape(rows);
    }

    /** The squares of the card, in the order of its shape's cells. */
    int[] cells() {
        return java.util.stream.IntStream.range(0, grid.length).filter(i -> grid[i] != OUT).toArray();
    }

    int[] painted() {
        return Arrays.stream(grid).filter(v -> v != OUT).toArray();
    }

    void paint(int[] colours) {
        int[] cells = cells();
        for (int i = 0; i < cells.length; i++) grid[cells[i]] = colours[i];
        invalidate();
    }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        place();
    }

    private void place() {
        invalidate();
        if (w == 0 || getWidth() == 0) return;
        side = Math.min(getWidth(), getHeight()) - line.getStrokeWidth();
        cell = (float) Math.floor(side * (free ? .94f : .91f) / Math.max(3, Math.max(w, h)));
        x0 = Math.round((getWidth() - cell * w) / 2);
        y0 = Math.round((getHeight() - cell * h) / 2);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return true;
        int x = (int) Math.floor((e.getX() - x0) / cell), y = (int) Math.floor((e.getY() - y0) / cell);
        int at = x < 0 || y < 0 || x >= w || y >= h ? -1 : y * w + x;
        if (action == MotionEvent.ACTION_DOWN) {
            last = -1;
            if (at < 0 || !free && grid[at] == OUT) return false;
            getParent().requestDisallowInterceptTouchEvent(true);
            // Touching a square that is already so undoes it.
            stroke = brush == 0 ? grid[at] == OUT ? 0 : OUT : grid[at] == brush ? 0 : brush;
        }
        if (at < 0 || at == last || !free && grid[at] == OUT) return true;
        last = at;
        if (grid[at] == stroke || stroke == 0 && brush != 0 && grid[at] == OUT) return true;
        if (stroke == 0 && brush == 0 && grid[at] > 0) return true; // drawing the shape leaves the colours alone
        grid[at] = stroke;
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        invalidate();
        changed.run();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        float l = (getWidth() - side) / 2, t = (getHeight() - side) / 2, round = 12 * dp;
        fill.setColor(Ink.PAPER);
        canvas.drawRoundRect(l, t, l + side, t + side, round, round, fill);
        canvas.drawRoundRect(l, t, l + side, t + side, round, round, line);
        mark.setStrokeWidth(cell * .035f);
        for (int i = 0; i < grid.length; i++) {
            float x = x0 + i % w * cell, y = y0 + i / w * cell, cx = x + cell / 2, cy = y + cell / 2;
            int v = grid[i];
            if (v == OUT) {
                if (!free) continue;
                Ink.octagon(path, cx, cy, cell * .1f);
                fill.setColor(MakerView.DOT);
                canvas.drawPath(path, fill);
                continue;
            }
            float gap = v == 0 ? dp : 0; // bare squares stand apart, to be counted
            fill.setColor(v == 0 ? MakerView.DOT : Ink.of(v));
            canvas.drawRect(x + gap, y + gap, x + cell - gap, y + cell - gap, fill);
            if (v > 0 && marks) Ink.marks(canvas, mark, v, cx, cy, cell * .15f);
            if (v == 0 && brush > 0 && can != null && (can[i] >> brush & 1) != 0) {
                Ink.octagon(path, cx, cy, cell * .14f);
                fill.setColor(Ink.of(brush));
                canvas.drawPath(path, fill);
            }
        }
    }
}
