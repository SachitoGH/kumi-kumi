package com.sachito.kumikumi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.widget.Button;

/** A yellow sheet and a pink one, not quite lined up. Pressing the button lines them up. */
final class LayerButton extends Button {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path under = new Path(), over = new Path(), both = new Path();
    private final float dp;
    private float apart = 1;
    private ValueAnimator slide;

    LayerButton(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        setBackground(null);
        setStateListAnimator(null);
        setAllCaps(false);
        setTypeface(getResources().getFont(R.font.krona_one));
        setTextColor(Ink.LINE);
        setTextSize(17);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (dp == 0) return; // called by the parent's constructor
        float goal = isPressed() ? 0 : isFocused() && !isInTouchMode() ? 2 : 1;
        if (slide != null) slide.cancel();
        slide = ValueAnimator.ofFloat(apart, goal).setDuration(isPressed() ? 120 : 420);
        slide.addUpdateListener(v -> {
            apart = (float) v.getAnimatedValue();
            invalidate();
        });
        slide.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        float gap = 5 * dp, o = gap * apart / 2, m = gap, cut = 16 * dp;
        float r = getWidth() - m, b = getHeight() - m;
        Ink.chamfered(under, m + o, m - o, r + o, b - o, cut);
        Ink.chamfered(over, m - o, m + o, r - o, b + o, cut);
        both.op(under, over, Path.Op.INTERSECT);
        fill.setColor(Ink.of(Puzzle.Y));
        canvas.drawPath(under, fill);
        fill.setColor(Ink.of(Puzzle.M));
        canvas.drawPath(over, fill);
        fill.setColor(Ink.of(Puzzle.M | Puzzle.Y));
        canvas.drawPath(both, fill);
        super.onDraw(canvas);
    }
}
