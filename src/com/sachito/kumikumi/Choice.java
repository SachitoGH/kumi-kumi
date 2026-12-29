package com.sachito.kumikumi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;

/** One option among several: words, a card shape, or marked octagons. The chosen one is yellow, with an outline. */
final class Choice extends Button {
    /** Set one of these to draw it in place of words. */
    Shape shape;
    boolean showMarks;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line, mark;
    private final Path path = new Path();
    private final float dp;

    Choice(Context c, String words) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.3f * dp);
        mark = Ink.line(1.4f * dp);
        setBackground(null);
        setStateListAnimator(null);
        setAllCaps(false);
        setTypeface(getResources().getFont(R.font.krona_one));
        setTextColor(Ink.LINE);
        setTextSize(12);
        setMinWidth(0);
        setMinimumWidth(0);
        setPadding(0, 0, 0, 0);
        setText(words);
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.RadioButton");
        info.setCheckable(true);
        info.setChecked(isSelected());
    }

    @Override public void setEnabled(boolean on) {
        super.setEnabled(on);
        setAlpha(on ? 1 : .35f);
    }

    @Override protected void onDraw(Canvas canvas) {
        float o = line.getStrokeWidth() / 2, w = getWidth(), h = getHeight(), round = 8 * dp;
        boolean on = isSelected();
        fill.setColor(on ? Ink.of(Puzzle.Y) : isPressed() || isFocused() ? Ink.mix(Ink.PAPER, Ink.of(Puzzle.Y), .4f) : GROUND);
        canvas.drawRoundRect(o, o, w - o, h - o, round, round, fill);
        if (on) canvas.drawRoundRect(o, o, w - o, h - o, round, round, line);
        if (shape != null) {
            float cell = (float) Math.floor(Math.min(w, h) * .62f / Math.max(shape.w, shape.h));
            float x = Math.round((w - cell * shape.w) / 2), y = Math.round((h - cell * shape.h) / 2);
            fill.setColor(Ink.LINE);
            for (int i = 0; i < shape.n; i++) {
                float l = x + shape.x[i] * cell, t = y + shape.y[i] * cell;
                canvas.drawRect(l, t, l + cell, t + cell, fill);
            }
        } else if (showMarks) {
            int[] colours = {Puzzle.C, Puzzle.M, Puzzle.Y};
            float r = Math.min(h * .27f, w * .13f);
            for (int i = 0; i < 3; i++) {
                float x = w / 2 + (i - 1) * r * 2.3f;
                Ink.octagon(path, x, h / 2, r);
                fill.setColor(Ink.of(colours[i]));
                canvas.drawPath(path, fill);
                if (on) canvas.drawPath(path, line); // the yellow one would vanish on yellow
                Ink.marks(canvas, mark, colours[i], x, h / 2, r * .5f);
            }
        } else super.onDraw(canvas);
    }

    private static final int GROUND = 0xFFF3F4F5;
}
