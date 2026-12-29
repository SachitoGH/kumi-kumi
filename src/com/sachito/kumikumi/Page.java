package com.sachito.kumikumi;

import android.content.Context;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A page that slides over the others. */
abstract class Page extends LinearLayout {
    private static final PathInterpolator EASE = new PathInterpolator(.2f, 0, 0, 1);

    final float dp;
    private boolean open;

    Page(Context c) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setBackgroundColor(c.getColor(R.color.ground));
        setClickable(true); // nothing below may be touched
        setVisibility(GONE);
    }

    final int px(float d) {
        return Math.round(d * dp);
    }

    final TextView text(int size) {
        TextView t = new TextView(getContext());
        t.setTypeface(getResources().getFont(R.font.krona_one));
        t.setTextColor(Ink.LINE);
        t.setTextSize(size);
        return t;
    }

    final LayoutParams row(int height, float weight, int side, int above) {
        LayoutParams p = new LayoutParams(-1, height, weight);
        p.setMargins(px(side), px(above), px(side), 0);
        return p;
    }

    final boolean isOpen() {
        return open;
    }

    void open() {
        if (open) return;
        open = true;
        setVisibility(VISIBLE);
        setTranslationY(getResources().getDisplayMetrics().heightPixels);
        animate().translationY(0).setDuration(520).setInterpolator(EASE).withEndAction(null);
    }

    void close() {
        if (!open) return;
        open = false;
        animate().translationY(getHeight()).setDuration(340).setInterpolator(EASE).withEndAction(() -> {
            if (!open) setVisibility(GONE);
        });
    }
}
