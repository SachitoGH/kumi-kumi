package com.sachito.kumikumi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/** A colour to paint with, or 0 for a bare square. The chosen one is bigger, with an outline; one that fits nowhere is pale. */
final class Swatch extends View {
    final int colour;
    boolean marks;
    private boolean fits = true;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line, mark;
    private final Path path = new Path();
    private final float dp;

    Swatch(Context c, int colour, int name) {
        super(c);
        this.colour = colour;
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.6f * dp);
        mark = Ink.line(1.5f * dp);
        setContentDescription(c.getString(name));
        setClickable(true);
        setFocusable(true);
    }

    void setFits(boolean on) {
        fits = on;
        invalidate();
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.RadioButton");
        info.setCheckable(true);
        info.setChecked(isSelected());
    }

    @Override protected void onDraw(Canvas canvas) {
        float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) - 2 * dp;
        if (!isSelected()) r *= .78f;
        int paint = colour == 0 ? PaintView.BARE : Ink.of(colour);
        fill.setColor(fits || isSelected() ? paint : Ink.mix(paint, getContext().getColor(R.color.ground), .72f));
        if (colour == 0) {
            r *= .82f;
            canvas.drawRect(x - r, y - r, x + r, y + r, fill);
            canvas.drawRect(x - r, y - r, x + r, y + r, line);
            canvas.drawLine(x - r * .45f, y, x + r * .45f, y, mark);
            canvas.drawLine(x, y - r * .45f, x, y + r * .45f, mark);
            return;
        }
        Ink.octagon(path, x, y, r);
        canvas.drawPath(path, fill);
        if (isSelected()) canvas.drawPath(path, line);
        if (marks) Ink.marks(canvas, mark, colour, x, y, r * .4f);
    }
}
