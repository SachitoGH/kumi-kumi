package com.sachito.kumikumi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.OvershootInterpolator;

/** A small bookmark: an outline, or pink if the card is kept. */
final class KeepView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line;
    private final Path path = new Path();
    private final float dp;
    private float full;
    private ValueAnimator way;

    KeepView(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.4f * dp);
        fill.setColor(Ink.of(Puzzle.M));
        setClickable(true);
        setFocusable(true);
        setContentDescription(c.getString(R.string.keep));
    }

    void set(boolean on, boolean animate) {
        if (isSelected() == on) return;
        setSelected(on);
        if (way != null) way.cancel();
        way = ValueAnimator.ofFloat(full, on ? 1 : 0).setDuration(animate ? 320 : 0);
        if (on) way.setInterpolator(new OvershootInterpolator(2.5f));
        way.addUpdateListener(v -> {
            full = (float) v.getAnimatedValue();
            invalidate();
        });
        way.start();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setCheckable(true);
        info.setChecked(isSelected());
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = 13 * dp, h = 18 * dp, x = getWidth() - w / 2 - dp, y = getHeight() / 2f;
        if (full > 0) {
            ribbon(x, y, w * full, h * full);
            canvas.drawPath(path, fill);
        }
        ribbon(x, y, w, h);
        canvas.drawPath(path, line);
    }

    private void ribbon(float x, float y, float w, float h) {
        path.rewind();
        path.moveTo(x - w / 2, y - h / 2);
        path.lineTo(x + w / 2, y - h / 2);
        path.lineTo(x + w / 2, y + h / 2);
        path.lineTo(x, y + h / 2 - w * .42f);
        path.lineTo(x - w / 2, y + h / 2);
        path.close();
    }
}
