package com.sachito.kumikumi;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

/** The game's colours and shapes. */
final class Ink {
    static final int LINE = 0xFF141414, PAPER = Color.WHITE;
    private static final int[] FLAT = {
        PAPER, 0xFF2DB6E4, 0xFFDE5694, 0xFF7A5FA5, 0xFFF0E124, 0xFF45AA6E, 0xFFE97B1C};

    /** colour is a mix of Puzzle.C, M and Y. */
    static int of(int colour) {
        return FLAT[colour];
    }

    /** The same tile colour twice is the same colour, a little deeper. */
    static int stacked(int a, int b) {
        return a == b ? mix(of(a), LINE, .13f) : of(a | b);
    }

    static int mix(int a, int b, float t) {
        return Color.rgb(
            Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
            Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
            Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    /**
     * Marks for eyes that confuse the colours: blue is a bar across, pink a bar down, yellow a ring.
     * A mixed colour shows both of its marks, so violet is a plus.
     */
    static void marks(Canvas canvas, Paint line, int colour, float x, float y, float r) {
        if ((colour & Puzzle.C) != 0) canvas.drawLine(x - r, y, x + r, y, line);
        if ((colour & Puzzle.M) != 0) canvas.drawLine(x, y - r, x, y + r, line);
        if ((colour & Puzzle.Y) != 0) canvas.drawCircle(x, y, r * .62f, line);
    }

    static Paint line(float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(LINE);
        return p;
    }

    static void octagon(Path p, float cx, float cy, float r) {
        chamfered(p, cx - r, cy - r, cx + r, cy + r, r * (1 - .41421356f));
    }

    static void chamfered(Path p, float l, float t, float r, float b, float cut) {
        p.rewind();
        p.moveTo(l + cut, t);
        p.lineTo(r - cut, t);
        p.lineTo(r, t + cut);
        p.lineTo(r, b - cut);
        p.lineTo(r - cut, b);
        p.lineTo(l + cut, b);
        p.lineTo(l, b - cut);
        p.lineTo(l, t + cut);
        p.close();
    }

    private Ink() { }
}
