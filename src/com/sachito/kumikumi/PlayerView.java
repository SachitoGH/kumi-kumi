package com.sachito.kumikumi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** One player's cards: three octagons that fill up. */
final class PlayerView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line;
    private final Path path = new Path();
    private final float dp;
    private final int colour;
    private final String name;
    private int won;

    PlayerView(Context c, int colour, String name) {
        super(c);
        this.colour = colour;
        this.name = name;
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.3f * dp);
        setClickable(true);
        setFocusable(true);
    }

    void setWon(int cards) {
        won = cards;
        setContentDescription(name + ", " + getResources().getQuantityString(R.plurals.cards, cards, cards));
        invalidate();
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        float o = line.getStrokeWidth() / 2, w = getWidth(), h = getHeight(), round = 8 * dp;
        fill.setColor(isPressed() || isFocused() ? Ink.mix(Ink.PAPER, Ink.of(colour), .25f) : Ink.PAPER);
        canvas.drawRoundRect(o, o, w - o, h - o, round, round, fill);
        canvas.drawRoundRect(o, o, w - o, h - o, round, round, line);
        float r = Math.min(h * .3f, w * .125f), step = r * 2.35f;
        for (int i = 0; i < Game.CARDS_TO_WIN; i++) {
            Ink.octagon(path, w / 2 + (i - 1) * step, h / 2, r);
            fill.setColor(i < won ? Ink.of(colour) : Ink.mix(Ink.PAPER, Ink.of(colour), .22f));
            canvas.drawPath(path, fill);
        }
    }
}
