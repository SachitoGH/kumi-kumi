package com.sachito.kumikumi;

import android.content.Context;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The cards the player kept or made, and the way to make one. */
final class CardsPage extends Page {
    private static final int ACROSS = 3;

    private final Game game;
    private final Consumer<Puzzle> play;
    private final Runnable make, closed;
    private final LinearLayout list;
    private final TextView hint;
    /** Cards taken away: they go when the page closes, and can be had back until then. */
    private final List<Puzzle> gone = new ArrayList<>();

    CardsPage(Context c, Game game, Consumer<Puzzle> play, Runnable make, Runnable closed) {
        super(c);
        this.game = game;
        this.play = play;
        this.make = make;
        this.closed = closed;
        TextView title = text(26);
        title.setText(R.string.my_cards);
        title.setAccessibilityHeading(true);
        addView(title, row(-2, 0, 24, 22));
        hint = text(12);
        hint.setLineSpacing(0, 1.3f);
        addView(hint, row(-2, 0, 24, 8));
        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(c);
        list.setOrientation(VERTICAL);
        list.setPadding(0, 0, 0, px(16));
        scroll.addView(list);
        addView(scroll, row(0, 1, 18, 14));
        QuietButton back = new QuietButton(c, Gravity.CENTER);
        back.setText(R.string.back);
        back.setOnClickListener(v -> close());
        addView(back, row(px(52), 0, 24, 2));
    }

    @Override void open() {
        fill();
        super.open();
    }

    @Override void close() {
        for (Puzzle p : gone) game.keep(p, false);
        gone.clear();
        super.close();
        closed.run();
    }

    /** A card was just made. */
    void fill() {
        list.removeAllViews();
        List<Puzzle> cards = game.cards();
        hint.setText(cards.isEmpty() ? R.string.cards_none : R.string.cards_hint);
        LinearLayout row = null;
        int cells = (cards.size() / ACROSS + 1) * ACROSS; // one more, to make a card
        for (int i = 0; i < cells; i++) {
            if (i % ACROSS == 0) {
                row = new LinearLayout(getContext());
                list.addView(row, new LayoutParams(-1, -2));
            }
            View v = i > cards.size() ? new View(getContext()) : thumb(i == 0 ? null : cards.get(i - 1));
            LayoutParams p = new LayoutParams(0, i > cards.size() ? 1 : -2, 1);
            p.setMargins(px(6), px(6), px(6), px(6));
            row.addView(v, p);
        }
    }

    private View thumb(Puzzle card) {
        Thumb t = new Thumb(getContext(), card == null ? null : card.shape, card == null ? null : card.target, game.marks);
        if (card == null) {
            t.setOnClickListener(v -> make.run());
            return t;
        }
        t.setAlpha(gone.contains(card) ? .25f : 1);
        t.setOnClickListener(v -> {
            if (gone.contains(card)) toggle(t, card);
            else {
                close();
                play.accept(card);
            }
        });
        t.setOnLongClickListener(v -> {
            toggle(t, card);
            return true;
        });
        return t;
    }

    private void toggle(View t, Puzzle card) {
        boolean back = gone.remove(card);
        if (!back) gone.add(card);
        t.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        t.animate().alpha(back ? 1 : .25f).setDuration(220);
    }
}
