package com.sachito.kumikumi;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Making a card by painting it. All the cards of the shape are counted once; after each touch the page says how many are left,
 * or why there is none, and shows the last few.
 */
final class PaintPane extends LinearLayout {
    private static final int FEW = 30;
    private static final int[] COLOURS = {Puzzle.C, Puzzle.M, Puzzle.Y, Puzzle.C | Puzzle.M, Puzzle.C | Puzzle.Y, Puzzle.M | Puzzle.Y, 0};
    private static final int[] NAMES = {R.string.cyan, R.string.magenta, R.string.yellow, R.string.violet, R.string.green, R.string.orange,
        R.string.square};

    private final Page page;
    private final Runnable changed;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Map<String, Patterns> known = new HashMap<>();
    private final Random random = new Random();
    private final Choice[] shapes = new Choice[Shape.ALL.length + 1];
    private final Swatch[] swatches = new Swatch[COLOURS.length];
    private final TextView title, words;
    private final PaintView view;
    private final LinearLayout strip;
    private final HorizontalScrollView few;
    private int pick;
    private Patterns.Left left;
    /** The card, once it is all painted and can be made. */
    Puzzle card;

    PaintPane(Context c, Page page, Runnable changed) {
        super(c);
        this.page = page;
        this.changed = changed;
        setOrientation(VERTICAL);
        LinearLayout row = new LinearLayout(c);
        for (int i = 0; i < shapes.length; i++) {
            boolean own = i == Shape.ALL.length;
            Choice k = new Choice(c, own ? c.getString(R.string.own_shape) : "");
            if (!own) {
                k.shape = Shape.ALL[i];
                k.setContentDescription(getResources().getStringArray(R.array.shapes)[i]);
            }
            int which = i;
            k.setOnClickListener(v -> start(which));
            LayoutParams p = new LayoutParams(0, -1, 1);
            p.setMargins(page.px(4), 0, page.px(4), 0);
            row.addView(k, p);
            shapes[i] = k;
        }
        addView(row, page.row(page.px(46), 0, 20, 8));
        title = page.text(20);
        title.setMaxLines(1);
        title.setAutoSizeTextTypeUniformWithConfiguration(11, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(title, page.row(page.px(32), 0, 24, 10));
        view = new PaintView(c, this::count);
        addView(view, page.row(0, 1, 24, 6));
        row = new LinearLayout(c);
        for (int i = 0; i < COLOURS.length; i++) {
            Swatch s = new Swatch(c, COLOURS[i], NAMES[i]);
            s.setOnClickListener(v -> {
                brush(s.colour);
                count();
            });
            row.addView(s, new LayoutParams(0, -1, 1));
            swatches[i] = s;
        }
        addView(row, page.row(page.px(48), 0, 20, 8));
        // The last cards, or a few words: in the same place, so that nothing moves.
        FrameLayout foot = new FrameLayout(c);
        words = page.text(12);
        words.setLineSpacing(0, 1.25f);
        foot.addView(words, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        few = new HorizontalScrollView(c);
        few.setHorizontalScrollBarEnabled(false);
        few.setClipToPadding(false);
        strip = new LinearLayout(c);
        few.addView(strip, new FrameLayout.LayoutParams(-2, -1));
        foot.addView(few, new FrameLayout.LayoutParams(-1, -1));
        addView(foot, page.row(page.px(66), 0, 24, 6));
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        worker.shutdownNow();
    }

    void open(boolean marks) {
        view.marks = marks;
        for (Swatch s : swatches) s.marks = marks;
        start(0);
    }

    private void start(int which) {
        pick = which;
        boolean own = which == Shape.ALL.length;
        for (int i = 0; i < shapes.length; i++) shapes[i].setSelected(i == which);
        swatches[COLOURS.length - 1].setVisibility(own ? VISIBLE : GONE);
        view.start(own ? null : Shape.ALL[which]);
        brush(own ? 0 : Puzzle.C);
        count();
    }

    void clear() {
        start(pick);
    }

    boolean dirty() {
        if (view.free) return view.cells().length > 0;
        for (int v : view.grid) if (v > 0) return true;
        return false;
    }

    /** Some squares are bare, and there is a way to fill them. */
    boolean canFill() {
        return left != null && left.count > 0 && card == null;
    }

    /** Paints the bare squares at random. */
    void fill() {
        Patterns all = known.get(view.shape().rows());
        view.paint(all.pick(view.painted(), random.nextInt(left.count)));
        count();
    }

    private void brush(int colour) {
        view.brush = colour;
        view.invalidate();
        for (Swatch s : swatches) s.setSelected(s.colour == colour);
    }

    // ---- What is left ----

    private void count() {
        Shape shape = view.shape();
        left = null;
        card = null;
        view.can = null;
        int n = shape == null ? 0 : shape.n;
        if (n < 6 || n > 12) {
            say(n == 0 ? R.string.draw_shape : n < 6 ? R.string.too_small : R.string.too_big, n < 6 ? 6 - n : 0);
            return;
        }
        String rows = shape.rows();
        Patterns all = known.get(rows);
        if (all != null) {
            show(all);
            return;
        }
        title.setText("…");
        words.setText("");
        few(null);
        changed.run();
        worker.execute(() -> {
            Patterns p = new Patterns(shape);
            post(() -> {
                if (known.size() > 8) known.clear(); // each can be a megabyte
                known.put(rows, p);
                Shape on = view.shape();
                if (on != null && on.rows().equals(rows)) show(p);
            });
        });
    }

    private void show(Patterns all) {
        int[] painted = view.painted(), cells = view.cells();
        left = all.left(painted, FEW);
        view.can = new int[view.grid.length];
        int anywhere = 0;
        for (int i = 0; i < cells.length; i++) {
            view.can[cells[i]] = left.can[i];
            if (painted[i] == 0) anywhere |= left.can[i];
        }
        int bare = 0;
        for (int v : painted) if (v == 0) bare++;
        for (Swatch s : swatches) s.setFits(s.colour == 0 || bare == 0 || (anywhere >> s.colour & 1) != 0);
        view.invalidate();
        if (all.size() == 0) {
            say(R.string.impossible, 0);
            words.setText(R.string.bad_shape);
            return;
        }
        if (left.count == 0) {
            say(R.string.impossible, 0);
            words.setText(why(all.shape, painted));
            return;
        }
        if (bare == 0) {
            card = Puzzle.of(all.shape, painted);
            say(R.string.possible, 0);
            words.setText(about(getContext(), card));
            return;
        }
        title.setText(getResources().getQuantityString(R.plurals.possible, left.count, NumberFormat.getIntegerInstance().format(left.count)));
        words.setText(left.count > FEW ? getResources().getString(view.free && view.brush == 0 ? R.string.then_paint : R.string.paint_hint) : "");
        few(left.count <= FEW ? all.shape : null);
        changed.run();
    }

    private void say(int what, int n) {
        title.setText(n > 0 ? getResources().getQuantityString(R.plurals.too_small, n, n) : getResources().getString(what));
        words.setText(view.free && (view.can == null) ? getResources().getString(R.string.shape_hint) : "");
        few(null);
        for (Swatch s : swatches) if (view.can == null) s.setFits(true);
        changed.run();
    }

    /** Solutions and level of a finished card. */
    static String about(Context c, Puzzle p) {
        return c.getResources().getQuantityString(R.plurals.about, p.solutions, p.solutions,
            c.getResources().getStringArray(R.array.levels)[Generator.levelOf(p)]);
    }

    /** The reason, if it is one that can be counted. */
    private String why(Shape shape, int[] painted) {
        int[] base = {Puzzle.C, Puzzle.M, Puzzle.Y};
        for (int i = 0; i < 3; i++) {
            int n = 0;
            for (int v : painted) if ((v & base[i]) != 0) n++;
            if (n > 4) return getResources().getString(R.string.too_much, getResources().getString(NAMES[i]), n);
        }
        int doubled = 2 * Puzzle.TILES.length - shape.n;
        if (Puzzle.mixes(painted) > doubled) return doubled == 0 ? getResources().getString(R.string.no_mixes)
            : getResources().getQuantityString(R.plurals.too_mixed, doubled, doubled);
        return getResources().getString(R.string.no_way);
    }

    private void few(Shape shape) {
        few.setVisibility(shape == null ? GONE : VISIBLE);
        strip.removeAllViews();
        if (shape == null) return;
        few.scrollTo(0, 0);
        for (int i = 0; i < left.count; i++) {
            int[] colours = left.first[i];
            View t = new Thumb(getContext(), shape, colours, view.marks);
            t.setOnClickListener(v -> {
                view.paint(colours);
                count();
            });
            LayoutParams p = new LayoutParams(-2, -1);
            p.rightMargin = page.px(8);
            strip.addView(t, p);
        }
    }
}
