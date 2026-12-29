package com.sachito.kumikumi;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

import java.util.function.Consumer;

/** Where the player makes a card, by laying the six tiles or by painting it. */
final class MakerPage extends Page {
    private final MakerView view;
    private final PaintPane paint;
    private final Choice[] ways = new Choice[2];
    private final LayerButton done;
    private final QuietButton clear, fill;
    private boolean painting;

    MakerPage(Context c, Sounds sounds, Consumer<Puzzle> made) {
        super(c);
        LinearLayout tabs = new LinearLayout(c);
        for (int i = 0; i < 2; i++) {
            boolean second = i == 1;
            ways[i] = new Choice(c, c.getString(second ? R.string.by_colours : R.string.by_tiles));
            ways[i].setOnClickListener(v -> turnTo(second));
            LayoutParams p = new LayoutParams(0, -1, 1);
            p.setMargins(px(4), 0, px(4), 0);
            tabs.addView(ways[i], p);
        }
        addView(tabs, row(px(42), 0, 20, 8));
        view = new MakerView(c, sounds, this::refresh);
        addView(view, row(0, 1, 0, 0));
        paint = new PaintPane(c, this, this::refresh);
        addView(paint, row(0, 1, 0, 0));
        done = new LayerButton(c);
        done.setText(R.string.save);
        done.setOnClickListener(v -> {
            Puzzle card = painting ? paint.card : view.board.card();
            close();
            made.accept(card);
        });
        addView(done, row(px(72), 0, 19, 6));
        LinearLayout quiet = new LinearLayout(c);
        QuietButton back = new QuietButton(c, Gravity.START);
        back.setText(R.string.cancel);
        back.setOnClickListener(v -> close());
        quiet.addView(back, new LayoutParams(0, -1, 1));
        fill = new QuietButton(c, Gravity.CENTER);
        fill.setText(R.string.fill);
        fill.setOnClickListener(v -> paint.fill());
        quiet.addView(fill, new LayoutParams(0, -1, 1));
        clear = new QuietButton(c, Gravity.END);
        clear.setText(R.string.clear);
        clear.setOnClickListener(v -> {
            if (painting) paint.clear();
            else view.clear();
        });
        quiet.addView(clear, new LayoutParams(0, -1, 1));
        addView(quiet, row(px(52), 0, 24, 2));
    }

    void open(boolean marks) {
        view.start(marks);
        paint.open(marks);
        turnTo(painting);
        open();
    }

    private void turnTo(boolean second) {
        painting = second;
        for (int i = 0; i < 2; i++) ways[i].setSelected(second == (i == 1));
        view.setVisibility(second ? GONE : VISIBLE);
        paint.setVisibility(second ? VISIBLE : GONE);
        refresh();
    }

    private void refresh() {
        if (clear == null) return; // still being built
        boolean some = painting && paint.dirty();
        if (!painting) for (int[] t : view.board.at) some |= t != null;
        clear.setEnabled(some);
        fill.setVisibility(painting ? View.VISIBLE : View.INVISIBLE);
        fill.setEnabled(paint.canFill());
        boolean full = painting ? paint.card != null : view.board.full();
        done.setEnabled(full);
        done.animate().alpha(full ? 1 : .3f).setDuration(200);
    }
}
