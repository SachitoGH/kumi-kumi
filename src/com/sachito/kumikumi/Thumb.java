package com.sachito.kumikumi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A small card to touch, or a plus sign to make one. */
final class Thumb extends View {
    private final Shape shape;
    private final int[] target;
    private final boolean marks;
    private final float dp;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line, mark = Ink.line(1);
    private final Path path = new Path();

    /** shape is null for the plus sign. */
    Thumb(Context c, Shape shape, int[] target, boolean marks) {
        super(c);
        this.shape = shape;
        this.target = target;
        this.marks = marks;
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.3f * dp);
        setContentDescription(shape == null ? c.getString(R.string.make) : CardView.describe(c, shape, target));
        setClickable(true);
        setFocusable(true);
    }

    /** Square: as high as it is wide, or as wide as it is high if only that is known. */
    @Override protected void onMeasure(int w, int h) {
        int side = MeasureSpec.getMode(w) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(w) : MeasureSpec.getSize(h);
        setMeasuredDimension(side, side);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float o = line.getStrokeWidth() / 2, w = getWidth(), round = 8 * dp;
        fill.setColor(isPressed() || isFocused() ? Ink.mix(Ink.PAPER, Ink.of(Puzzle.Y), .4f) : Ink.PAPER);
        canvas.drawRoundRect(o, o, w - o, w - o, round, round, fill);
        canvas.drawRoundRect(o, o, w - o, w - o, round, round, line);
        if (shape == null) {
            float r = w * .24f, arm = r * .45f;
            Ink.octagon(path, w / 2, w / 2, r);
            fill.setColor(Ink.of(Puzzle.Y));
            canvas.drawPath(path, fill);
            mark.setStrokeWidth(2.4f * dp);
            canvas.drawLine(w / 2 - arm, w / 2, w / 2 + arm, w / 2, mark);
            canvas.drawLine(w / 2, w / 2 - arm, w / 2, w / 2 + arm, mark);
            return;
        }
        float cell = (float) Math.floor(w * .84f / Math.max(3, Math.max(shape.w, shape.h)));
        float x = Math.round((w - cell * shape.w) / 2), y = Math.round((w - cell * shape.h) / 2);
        mark.setStrokeWidth(cell * .05f);
        for (int i = 0; i < shape.n; i++) {
            float l = x + shape.x[i] * cell, t = y + shape.y[i] * cell;
            fill.setColor(Ink.of(target[i]));
            canvas.drawRect(l, t, l + cell, t + cell, fill);
            if (marks) Ink.marks(canvas, mark, target[i], l + cell / 2, t + cell / 2, cell * .17f);
        }
    }
}
