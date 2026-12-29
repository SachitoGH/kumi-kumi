package com.sachito.kumikumi;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;

/** The options, on a sheet that slides over the page. Changes apply when it closes. */
final class OptionsPanel extends FrameLayout {
    private static final PathInterpolator EASE = new PathInterpolator(.2f, 0, 0, 1);

    private final Game game;
    private final Runnable closed;
    private final float dp;
    private final View shade;
    private final ScrollView sheet;
    private final LinearLayout list;
    private final Choice[] shapes = new Choice[Shape.ALL.length + 1], modes = new Choice[MODES.length],
        clock = new Choice[2], marks = new Choice[2], sound = new Choice[2];
    /** The order they are shown in. */
    private static final int[] MODES = {Game.FREE, Game.SPRINT, Game.SURVIVAL, 2, 3, 4};
    private final TextView hint;
    private final Updater updater;
    private final LinearLayout updateRow;
    private final Choice update;
    private boolean open;

    private final Choice number;
    /** The number of the card on show, or -1. */
    private long code = -1;

    /** cards: opens the player's own cards. play: a card found by its number. */
    OptionsPanel(Context c, Game game, Updater updater, Runnable closed, Runnable cards, Consumer<Puzzle> play) {
        super(c);
        this.game = game;
        this.closed = closed;
        this.updater = updater;
        dp = getResources().getDisplayMetrics().density;
        setVisibility(GONE);

        shade = new View(c);
        shade.setBackgroundColor(0x59141414);
        shade.setOnClickListener(v -> close());
        shade.setContentDescription(c.getString(R.string.close));
        addView(shade, new LayoutParams(-1, -1));

        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        sheet = new ScrollView(c) {
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = Ink.line(1.4f * dp);
            private final Path path = new Path();

            @Override public void draw(Canvas canvas) {
                float o = line.getStrokeWidth() / 2, cut = 26 * dp, w = getWidth(), h = getScrollY() + getHeight() + 2 * cut, t = getScrollY() + o;
                Ink.chamfered(path, o, t, w - o, h, cut);
                fill.setColor(Ink.PAPER);
                canvas.drawPath(path, fill);
                super.draw(canvas);
                canvas.drawPath(path, line);
            }
        };
        sheet.setVerticalScrollBarEnabled(false);
        sheet.setClickable(true); // a touch between two options must not close the sheet
        sheet.addView(list);
        LayoutParams bottom = new LayoutParams(-1, -2, android.view.Gravity.BOTTOM);
        addView(sheet, bottom);

        updateRow = row(50);
        ((LinearLayout.LayoutParams) updateRow.getLayoutParams()).topMargin = px(22);
        update = add(updateRow, "");
        update.setSelected(true);
        update.setOnClickListener(v -> updater.fetch());

        title(R.string.shape, 22);
        LinearLayout row = null;
        for (int i = 0; i < shapes.length; i++) {
            if (i % 4 == 0) row = row(60);
            int pick = pick(i);
            Choice k = add(row, pick == Game.ANY ? "?" : "");
            if (pick == Game.ANY) k.setTextSize(24);
            else k.shape = Shape.ALL[i];
            k.setContentDescription(shapeName(pick));
            k.setOnClickListener(v -> {
                game.shape = pick;
                refresh();
            });
            shapes[i] = k;
        }

        row = row(46);
        Choice mine = add(row, c.getString(R.string.my_cards));
        mine.setOnClickListener(v -> {
            close();
            cards.run();
        });

        title(R.string.play, 22);
        int[] words = {R.string.free, R.string.sprint, R.string.survival};
        for (int i = 0; i < MODES.length; i++) {
            if (i % 3 == 0) row = row(46);
            Choice k = add(row, i < 3 ? c.getString(words[i]) : c.getString(R.string.players, MODES[i]));
            int pick = MODES[i];
            k.setOnClickListener(v -> {
                game.mode = pick;
                refresh();
            });
            modes[i] = k;
        }
        hint = text(12);
        hint.setMinLines(2);
        hint.setLineSpacing(0, 1.25f);
        list.addView(hint, across(-2, 12));

        pair(R.string.clock, R.string.without, R.string.with, clock, on -> game.clock = on);
        pair(R.string.marks, R.string.without, 0, marks, on -> game.marks = on);
        marks[1].showMarks = true;
        marks[1].setContentDescription(c.getString(R.string.with));
        pair(R.string.sound, R.string.without, R.string.with, sound, on -> game.sound = on);

        row = row(40);
        ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = px(18);
        number = add(row, "");
        number.setTextSize(11);
        number.setOnClickListener(v -> {
            c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Kumi Kumi", Long.toString(code)));
            number.setText(R.string.copied);
        });
        Choice enter = add(row, c.getString(R.string.enter_number));
        enter.setTextSize(11);
        enter.setOnClickListener(v -> ask(play));

        TextView version = text(10);
        version.setText(c.getString(R.string.version, Updater.version(c)));
        version.setAlpha(.55f);
        version.setGravity(android.view.Gravity.CENTER);
        list.addView(version, across(-2, 18));
        showUpdate();
    }

    /** Asks for the number of a card, and plays it. */
    private void ask(Consumer<Puzzle> play) {
        EditText field = new EditText(getContext());
        field.setInputType(InputType.TYPE_CLASS_NUMBER); // a number pasted with its spaces loses them
        field.setHint(R.string.number_hint);
        FrameLayout around = new FrameLayout(getContext());
        around.setPadding(px(20), px(8), px(20), 0);
        around.addView(field);
        AlertDialog dialog = new AlertDialog.Builder(getContext()).setTitle(R.string.enter_number).setView(around)
            .setPositiveButton(R.string.play_number, null).setNegativeButton(R.string.back, null).create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        field.requestFocus();
        // Set here, so that a wrong number leaves the question open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String digits = field.getText().toString().replaceAll("\\D", "");
            Puzzle p = digits.isEmpty() || digits.length() > 15 ? null : Code.card(Long.parseLong(digits));
            if (p == null) {
                field.setError(getResources().getString(R.string.no_card));
                return;
            }
            dialog.dismiss();
            close();
            play.accept(p);
        });
    }

    /** The card on show, or null if it is hidden. */
    void setCard(Puzzle p) {
        code = p == null ? -1 : Code.of(p);
        number.setEnabled(code >= 0);
        number.setText(code < 0 ? getResources().getString(R.string.no_number) : getResources().getString(R.string.number, Code.text(code)));
    }

    private interface Switch {
        void set(boolean on);
    }

    /** One line: what it is, then its two choices. */
    private void pair(int name, int off, int on, Choice[] into, Switch what) {
        LinearLayout row = row(44);
        TextView t = text(13);
        t.setText(name);
        t.setMaxLines(1);
        t.setAutoSizeTextTypeUniformWithConfiguration(9, 13, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        t.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1.15f);
        p.leftMargin = px(4);
        row.addView(t, p);
        for (int i = 0; i < 2; i++) {
            boolean yes = i == 1;
            int words = yes ? on : off;
            Choice k = add(row, words == 0 ? "" : getResources().getString(words));
            k.setOnClickListener(v -> {
                what.set(yes);
                refresh();
            });
            into[i] = k;
        }
    }

    /** What the i-th shape button stands for: the list, then any shape. */
    private static int pick(int i) {
        return i < Shape.ALL.length ? i : Game.ANY;
    }

    private String shapeName(int pick) {
        return pick == Game.ANY ? getResources().getString(R.string.any_shape) : getResources().getStringArray(R.array.shapes)[pick];
    }

    private int px(float d) {
        return Math.round(d * dp);
    }

    private TextView text(int size) {
        TextView t = new TextView(getContext());
        t.setTypeface(getResources().getFont(R.font.krona_one));
        t.setTextColor(Ink.LINE);
        t.setTextSize(size);
        return t;
    }

    private TextView title(int words, int above) {
        TextView t = text(14);
        t.setText(words);
        t.setAccessibilityHeading(true);
        list.addView(t, across(-2, above));
        return t;
    }

    private LinearLayout.LayoutParams across(int height, int above) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, height);
        p.setMargins(px(24), px(above), px(24), 0);
        return p;
    }

    private LinearLayout row(int height) {
        LinearLayout r = new LinearLayout(getContext());
        LinearLayout.LayoutParams p = across(px(height), 8);
        p.leftMargin = p.rightMargin = px(20); // the choices bring the other 4
        list.addView(r, p);
        return r;
    }

    private Choice add(ViewGroup row, String words) {
        Choice k = new Choice(getContext(), words);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.setMargins(px(4), 0, px(4), 0);
        row.addView(k, p);
        return k;
    }

    /** The way to a new version, there only when there is one. */
    void showUpdate() {
        int state = updater.state();
        updateRow.setVisibility(state == Updater.NONE ? GONE : VISIBLE);
        update.setEnabled(state != Updater.FETCHING);
        update.setText(state == Updater.FETCHING ? getResources().getString(R.string.fetching)
            : state == Updater.FAILED ? getResources().getString(R.string.fetch_failed)
            : getResources().getString(R.string.update, updater.found()));
    }

    private void refresh() {
        for (int i = 0; i < shapes.length; i++) shapes[i].setSelected(game.shape == pick(i));
        for (int i = 0; i < modes.length; i++) modes[i].setSelected(game.mode == MODES[i]);
        choose(clock, game.timed(), !game.run());
        choose(marks, game.marks, true);
        choose(sound, game.sound, true);
        hint.setText(game.mode == Game.FREE ? game.clock ? R.string.clock_hint : R.string.free_hint : game.mode == Game.SPRINT ? R.string.sprint_hint
            : game.mode == Game.SURVIVAL ? R.string.survival_hint : R.string.versus_hint);
    }

    private static void choose(Choice[] pair, boolean on, boolean open) {
        pair[0].setSelected(!on);
        pair[1].setSelected(on);
        for (Choice k : pair) k.setEnabled(open);
    }

    void setInsets(int top, int bottom) {
        list.setPadding(0, 0, 0, bottom + px(22));
        ((LayoutParams) sheet.getLayoutParams()).topMargin = top + px(12);
        requestLayout();
    }

    boolean isOpen() {
        return open;
    }

    void open() {
        if (open) return;
        open = true;
        refresh();
        setVisibility(VISIBLE);
        sheet.scrollTo(0, 0);
        shade.setAlpha(0);
        shade.animate().alpha(1).setDuration(300);
        sheet.setTranslationY(getResources().getDisplayMetrics().heightPixels);
        sheet.animate().translationY(0).setDuration(520).setInterpolator(EASE);
    }

    void close() {
        if (!open) return;
        open = false;
        shade.animate().alpha(0).setDuration(260);
        sheet.animate().translationY(sheet.getHeight()).setDuration(320).setInterpolator(EASE).withEndAction(() -> {
            if (!open) setVisibility(GONE);
        });
        closed.run();
    }
}
