package com.sachito.kumikumi;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

/** Draws see-through tiles: outline, two octagons, and the mixed colour wherever two octagons meet. */
final class Tiles {
    private static final int MOST = 6;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line, mark;
    private final Path[] octagons = new Path[2 * MOST];
    private final float[] cx = new float[2 * MOST], cy = new float[2 * MOST], radius = new float[2 * MOST];
    private final int[] colour = new int[2 * MOST];
    private final float[] size = new float[MOST], angle = new float[MOST];
    private final Path both = new Path();
    private final Matrix turn = new Matrix();
    private int count;

    Tiles(float stroke) {
        for (int i = 0; i < octagons.length; i++) octagons[i] = new Path();
        line = Ink.line(stroke);
        mark = Ink.line(1);
    }

    void clear() {
        count = 0;
    }

    /** A tile lying along the grid, from the centres of its two halves. */
    void add(float cell, float ax, float ay, int a, float bx, float by, int b) {
        add(cell, (ax + bx) / 2, (ay + by) / 2, ax != bx ? bx > ax ? 0 : 180 : by > ay ? 90 : 270, a, b);
    }

    /** A tile at any angle: 0 has its second half to the right, 90 below. */
    void add(float cell, float x, float y, float degrees, int a, int b) {
        size[count / 2] = cell;
        angle[count / 2] = degrees;
        double r = Math.toRadians(degrees);
        float dx = (float) Math.cos(r) * cell / 2, dy = (float) Math.sin(r) * cell / 2;
        put(cell, x - dx, y - dy, degrees, a);
        put(cell, x + dx, y + dy, degrees, b);
    }

    private void put(float cell, float x, float y, float degrees, int c) {
        cx[count] = x;
        cy[count] = y;
        colour[count] = c;
        radius[count] = cell * .43f;
        Ink.octagon(octagons[count], x, y, radius[count]);
        if (degrees % 90 != 0) {
            turn.setRotate(degrees, x, y);
            octagons[count].transform(turn);
        }
        count++;
    }

    void draw(Canvas canvas, boolean marks) {
        for (int i = 0; i < count; i++) {
            fill.setColor(Ink.of(colour[i]));
            canvas.drawPath(octagons[i], fill);
        }
        for (int i = 0; i < count; i++)
            for (int j = i / 2 * 2 + 2; j < count; j++) {
                float touch = 1.09f * (radius[i] + radius[j]); // up to their corners
                if (Math.abs(cx[i] - cx[j]) >= touch || Math.abs(cy[i] - cy[j]) >= touch) continue;
                both.op(octagons[i], octagons[j], Path.Op.INTERSECT);
                fill.setColor(Ink.stacked(colour[i], colour[j]));
                canvas.drawPath(both, fill);
            }
        for (int i = 0; marks && i < count; i++) {
            mark.setStrokeWidth(size[i / 2] * .035f);
            Ink.marks(canvas, mark, colour[i], cx[i], cy[i], size[i / 2] * .15f);
        }
        for (int t = 0; t < count / 2; t++) {
            float x = (cx[2 * t] + cx[2 * t + 1]) / 2, y = (cy[2 * t] + cy[2 * t + 1]) / 2;
            float half = size[t] / 2 - line.getStrokeWidth(), round = size[t] * .1f;
            canvas.save();
            canvas.rotate(angle[t], x, y);
            canvas.drawRoundRect(x - half - size[t] / 2, y - half, x + half + size[t] / 2, y + half, round, round, line);
            canvas.restore();
        }
    }
}
