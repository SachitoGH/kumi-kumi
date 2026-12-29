package com.sachito.kumikumi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** The five cards of a sprint, growing with their difficulty like the slider's stops. Done ones turn orange. */
final class StepsView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line;
    private final Path path = new Path();
    private final float dp;
    private int done;

    StepsView(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.3f * dp);
    }

    void setDone(int cards) {
        done = cards;
        setContentDescription(cards + " / " + Run.SPRINT_CARDS);
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float y = getHeight() / 2f, x = 0;
        for (int i = 0; i < Run.SPRINT_CARDS; i++) {
            float r = (8 + 1.6f * i) * dp;
            x += r + line.getStrokeWidth();
            Ink.octagon(path, x, y, r);
            fill.setColor(i < done ? Ink.of(Puzzle.M | Puzzle.Y) : Ink.of(Puzzle.Y));
            canvas.drawPath(path, fill);
            if (i == done) canvas.drawPath(path, line);
            x += r + 7 * dp;
        }
    }
}
