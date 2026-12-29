package com.sachito.kumikumi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.HapticFeedbackConstants;
import android.widget.SeekBar;

/** Yellow stops that grow with the difficulty; the pink octagon turns them orange when it lies on them. */
final class LevelSlider extends SeekBar {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path stop = new Path(), thumb = new Path(), both = new Path();
    private final float dp;
    private float at;
    private ValueAnimator slide;

    LevelSlider(Context c, int level) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        line.setColor(Ink.LINE);
        line.setStrokeWidth(1.3f * dp);
        setBackground(null);
        setSplitTrack(false);
        setMax(Generator.LEVELS - 1);
        int edge = Math.round(22 * dp);
        setPadding(edge, 0, edge, 0);
        setProgress(level);
        at = level;
    }

    /** Called by the listener whenever the level changes. */
    void glide() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (slide != null) slide.cancel();
        slide = ValueAnimator.ofFloat(at, getProgress()).setDuration(260);
        slide.addUpdateListener(v -> {
            at = (float) v.getAnimatedValue();
            invalidate();
        });
        slide.start();
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(48 * dp));
    }

    private float x(float level) {
        float track = getWidth() - getPaddingLeft() - getPaddingRight(), along = track * level / getMax();
        return getLayoutDirection() == LAYOUT_DIRECTION_RTL ? getWidth() - getPaddingRight() - along : getPaddingLeft() + along;
    }

    @Override protected void onDraw(Canvas canvas) {
        float y = getHeight() / 2f;
        canvas.drawLine(x(0), y, x(getMax()), y, line);
        Ink.octagon(thumb, x(at), y, 21 * dp);
        fill.setColor(Ink.of(Puzzle.M));
        canvas.drawPath(thumb, fill);
        for (int i = 0; i <= getMax(); i++) {
            Ink.octagon(stop, x(i), y, (6 + 2.4f * i) * dp);
            fill.setColor(Ink.of(Puzzle.Y));
            both.op(stop, thumb, Path.Op.DIFFERENCE);
            canvas.drawPath(both, fill);
            fill.setColor(Ink.of(Puzzle.M | Puzzle.Y));
            both.op(stop, thumb, Path.Op.INTERSECT);
            canvas.drawPath(both, fill);
        }
    }
}
