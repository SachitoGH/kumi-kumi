package com.sachito.kumikumi;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;

/** Just words, against one side. */
final class QuietButton extends Button {
    QuietButton(Context c, int side) {
        super(c);
        setBackground(null);
        setStateListAnimator(null);
        setAllCaps(false);
        setTypeface(getResources().getFont(R.font.krona_one));
        setTextColor(new ColorStateList(
            new int[][]{{-android.R.attr.state_enabled}, {android.R.attr.state_pressed}, {}},
            new int[]{0x4D141414, Ink.of(Puzzle.M), Ink.LINE}));
        setMaxLines(1);
        setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, TypedValue.COMPLEX_UNIT_SP);
        setGravity(side | Gravity.CENTER_VERTICAL);
        setPadding(0, 0, 0, 0);
    }
}
