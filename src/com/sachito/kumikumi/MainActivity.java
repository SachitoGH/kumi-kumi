package com.sachito.kumikumi;

import android.app.Activity;
import android.graphics.Insets;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int[] PLAYERS = {Puzzle.C, Puzzle.M, Puzzle.Y, Puzzle.C | Puzzle.Y};
    /**
     * With a clock: a blank card; one on its way; the clock running; stopped with the card on show; a run at its end;
     * paused with the card hidden.
     * Without a clock the phase stays at STOPPED.
     */
    private static final int BLANK = 0, COMING = 1, RUNNING = 2, STOPPED = 3, OVER = 4, PAUSED = 5;
    private static final int COUNT_MS = 650;

    private Generator generator; // used on the worker only
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler later = new Handler(Looper.getMainLooper());
    private Game game;
    private Sounds sounds;
    private HeaderView header;
    private CardView card;
    private LinearLayout strip, levelRow;
    private PlayerView[] players = {};
    private StepsView steps;
    private TextView score, record, levelName;
    private LevelSlider slider;
    private Button next, hint, solution;
    private OptionsPanel options;
    private Updater updater;
    private Button more;
    private CardsPage cards;
    private MakerPage maker;
    private KeepView keep;
    /** A card the player asked for: the next one to come. */
    private Puzzle wanted;
    private OnBackInvokedCallback back;
    private String[] levels;
    private float dp;

    private int asked, phase = STOPPED;
    private Run run = new Run(false);
    private long shownAt;
    private boolean newRecord;
    private int modeBefore, shapeBefore;
    private boolean clockBefore;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        dp = getResources().getDisplayMetrics().density;
        levels = getResources().getStringArray(R.array.levels);
        generator = new Generator(new Random(), new Deck(getResources().openRawResource(R.raw.hard)));
        game = new Game(this);
        sounds = new Sounds(this);
        sounds.on = game.sound;
        updater = new Updater(this, this::updateFound);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().setDecorFitsSystemWindows(false);
        // The phone lies on the table while everyone plays.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(build());

        card.setMarks(game.marks);
        header.setMarks(game.marks);
        arrange();
        Puzzle last = game.loadCard();
        if (game.timed()) blank(false);
        else if (last != null) {
            card.show(last, false, null);
        } else deal();
        refresh();
    }

    private View build() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setClipChildren(false); // tiles come and go outside the card
        page.setClipToPadding(false);
        int side = px(24);

        header = new HeaderView(this);
        header.setOnTile(this::take);
        page.addView(header, new LinearLayout.LayoutParams(-1, 0, 1));

        card = new CardView(this, sounds, header);
        card.setOnTap(this::cardTouched);
        card.setOnLift(() -> {
            game.lifted = true;
            game.save();
            refresh();
        });
        card.setOnPick(() -> {
            if (game.touched) return;
            game.touched = true;
            game.save();
            refresh();
        });
        page.addView(card, new LinearLayout.LayoutParams(0, 0));

        strip = new LinearLayout(this);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(strip, row(px(50), side, 14));

        levelRow = new LinearLayout(this);
        levelRow.setGravity(Gravity.CENTER_VERTICAL);
        levelName = words(14);
        levelName.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // the slider says it
        levelRow.addView(levelName, new LinearLayout.LayoutParams(0, -2, 1));
        keep = new KeepView(this);
        keep.setOnClickListener(v -> keep());
        levelRow.addView(keep, new LinearLayout.LayoutParams(px(56), -1));
        page.addView(levelRow, row(px(40), side, 9));

        slider = new LevelSlider(this, game.level);
        slider.setContentDescription(getString(R.string.difficulty));
        slider.setStateDescription(levels[game.level]);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            private boolean dragging;

            @Override public void onProgressChanged(SeekBar s, int progress, boolean user) {
                levelName.setText(levels[progress]);
                slider.setStateDescription(levels[progress]);
                slider.glide();
                if (!dragging) choose(progress); // keyboard or screen reader
            }

            @Override public void onStartTrackingTouch(SeekBar s) {
                dragging = true;
            }

            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                if (s.getProgress() != game.level) choose(s.getProgress());
            }
        });
        page.addView(slider, row(-2, side, 0));

        next = new LayerButton(this);
        next.setOnClickListener(v -> main());
        page.addView(next, row(px(72), side - px(5), 10));

        LinearLayout quiet = new LinearLayout(this);
        hint = new QuietButton(this, Gravity.START);
        hint.setOnClickListener(v -> hint());
        quiet.addView(hint, new LinearLayout.LayoutParams(0, -1, 1.25f));
        solution = new QuietButton(this, Gravity.CENTER);
        solution.setOnClickListener(v -> solution());
        quiet.addView(solution, new LinearLayout.LayoutParams(0, -1, 1));
        more = new QuietButton(this, Gravity.END);
        more.setText(R.string.options);
        more.setOnClickListener(v -> openOptions());
        quiet.addView(more, new LinearLayout.LayoutParams(0, -1, 1.25f));
        page.addView(quiet, row(px(52), side, 2));

        options = new OptionsPanel(this, game, updater, this::optionsClosed, () -> {
            cards.open();
            listenToBack();
        }, this::play);
        cards = new CardsPage(this, game, this::play, () -> maker.open(game.marks), () -> {
            backLeaves();
            refresh(); // the card on show may have been let go
        });
        maker = new MakerPage(this, sounds, made -> {
            game.keep(made, true);
            cards.fill();
        });
        FrameLayout root = new FrameLayout(this);
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        root.addView(options, new FrameLayout.LayoutParams(-1, -1));
        root.addView(cards, new FrameLayout.LayoutParams(-1, -1));
        root.addView(maker, new FrameLayout.LayoutParams(-1, -1));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            page.setPadding(bars.left, bars.top + px(6), bars.right, bars.bottom + px(6));
            options.setInsets(bars.top, bars.bottom);
            for (Page p : new Page[]{cards, maker}) p.setPadding(bars.left, bars.top + px(6), bars.right, bars.bottom + px(6));
            return WindowInsets.CONSUMED;
        });
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) v.post(this::sizeCard);
        });
        return root;
    }

    private TextView words(int size) {
        TextView t = new TextView(this);
        t.setTypeface(getResources().getFont(R.font.krona_one));
        t.setTextColor(Ink.LINE);
        t.setTextSize(size);
        return t;
    }

    private LinearLayout.LayoutParams row(int height, int side, int above) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, height);
        p.setMargins(side, px(above), side, 0);
        return p;
    }

    private int px(float d) {
        return Math.round(d * dp);
    }

    /** As wide as the page, unless the rows below and a bit of header would not fit. */
    private void sizeCard() {
        ViewGroup page = (ViewGroup) card.getParent();
        int rest = page.getPaddingTop() + page.getPaddingBottom() + px(96);
        for (int i = 0; i < page.getChildCount(); i++) {
            View v = page.getChildAt(i);
            if (v == header || v == card || v.getVisibility() == View.GONE) continue;
            v.measure(View.MeasureSpec.makeMeasureSpec(page.getWidth() - px(48), View.MeasureSpec.EXACTLY),
                ViewGroup.getChildMeasureSpec(0, 0, v.getLayoutParams().height));
            rest += v.getMeasuredHeight() + ((LinearLayout.LayoutParams) v.getLayoutParams()).topMargin;
        }
        int width = page.getWidth() - px(48), size = Math.max(px(120), Math.min(width, page.getHeight() - rest));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, size);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        card.setLayoutParams(p);
    }

    /** Sets out the page for the chosen mode. */
    private void arrange() {
        levelRow.setVisibility(game.run() ? View.GONE : View.VISIBLE);
        slider.setVisibility(game.run() ? View.GONE : View.VISIBLE);
        strip.removeAllViews();
        strip.setVisibility(game.mode == Game.FREE ? View.GONE : View.VISIBLE);
        players = new PlayerView[game.versus() ? game.mode : 0];
        String[] names = getResources().getStringArray(R.array.players);
        for (int i = 0; i < players.length; i++) {
            int who = i;
            PlayerView p = new PlayerView(this, PLAYERS[i], names[i]);
            p.setOnClickListener(v -> give(who));
            p.setOnLongClickListener(v -> takeBack(who));
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) at.leftMargin = px(8);
            strip.addView(p, at);
            players[i] = p;
        }
        if (game.run()) {
            steps = new StepsView(this);
            score = words(16);
            strip.addView(game.mode == Game.SPRINT ? steps : score, new LinearLayout.LayoutParams(0, -2, 1));
            if (game.mode == Game.SPRINT) steps.getLayoutParams().height = -1;
            record = words(13);
            strip.addView(record, new LinearLayout.LayoutParams(-2, -2));
        }
        strip.post(this::sizeCard);
    }

    /** Puts every word on the page in line with the state of the game. */
    private void refresh() {
        int winner = game.winner();
        boolean blank = card.blank(), running = phase == RUNNING, inRun = game.run() && phase != BLANK && phase != OVER;
        for (int i = 0; i < players.length; i++) players[i].setWon(game.won[i]);
        title();

        next.setText(winner >= 0 || phase == OVER ? R.string.new_match
            : phase == BLANK ? R.string.start
            : phase == PAUSED ? R.string.resume
            : (running || phase == COMING) && !game.versus() ? R.string.done
            : inRun ? R.string.next_card : R.string.new_card);

        if (canChange()) hint.setText(R.string.another);
        else if (game.run() && !card.seenNext()) hint.setText(getString(R.string.hint_costs, game.mode == Game.SPRINT ? "+" : "\u2212"));
        else hint.setText(R.string.hint);
        hint.setEnabled(canChange() || canHint());
        solution.setText(inRun ? R.string.stop : card.solving() ? R.string.hide : R.string.solution);
        solution.setEnabled(inRun || !blank && phase != COMING);

        levelName.setText(card.solving() && !game.touched ? getString(R.string.touch_hint)
            : card.solving() && phase != RUNNING ? card.solutions() == 1 ? getString(R.string.only_way)
                : getString(R.string.way, card.way() + 1, card.solutions())
            : running && !game.paused ? getString(R.string.pause_hint)
            : card.hinted() && !game.lifted ? getString(R.string.lift_hint)
            : !blank && game.kept(card.puzzle()) ? getString(R.string.kept)
            : levels[slider.getProgress()]);
        // Out of the way while a clock runs.
        boolean keeps = !blank && phase == STOPPED;
        keep.setVisibility(keeps ? View.VISIBLE : View.INVISIBLE);
        if (keeps) keep.set(game.kept(card.puzzle()), false);

        if (game.run()) {
            steps.setDone(run.cards);
            score.setText(getResources().getQuantityString(R.plurals.cards, run.cards, run.cards));
            long best = game.best();
            record.setText(newRecord ? getString(R.string.new_record) : best == 0 ? getString(R.string.no_record)
                : getString(R.string.record, game.mode == Game.SPRINT ? clock(best) : "" + best));
        }
    }

    /** The clock takes the place of the name while it matters, and stands beside the winner's. */
    private void title() {
        int winner = game.winner();
        boolean time = game.timed() && phase != BLANK && (run.used(now()) > 0 || phase == RUNNING || game.run());
        String clock = time ? clock(game.mode == Game.SURVIVAL ? run.left(now()) : run.used(now())) : "";
        if (winner >= 0) header.say(getResources().getStringArray(R.array.wins)[winner], clock);
        else header.say(time ? clock : getString(R.string.app_name), "");
    }

    private static long now() {
        return SystemClock.elapsedRealtime();
    }

    private String clock(long ms) {
        long tenths = ms / 100;
        return tenths < 600 ? String.format(Locale.getDefault(), "%.1f s", tenths / 10.0)
            : String.format(Locale.getDefault(), "%d:%04.1f", tenths / 600, tenths % 600 / 10.0);
    }

    // ---- What the buttons do ----

    private void main() {
        if (phase == COMING) return;
        if (phase == PAUSED) {
            resume();
            return;
        }
        if (phase == RUNNING && !game.versus()) {
            if (now() - shownAt > 800) cardDone(); // not a second tap meant for "Start"
            return;
        }
        if (!game.timed()) deal();
        else if (game.run() && phase == STOPPED) deal(); // between two cards of a run, no countdown
        else begin();
    }

    private void cardTouched() {
        if (phase == BLANK) begin();
        else if (phase == PAUSED) resume();
        else if (phase == RUNNING && now() - shownAt > 800) {
            card.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            game.paused = true;
            game.save();
            pause();
        }
    }

    /** The clock stops and the pattern is hidden: a pause is no time to think. */
    private void pause() {
        if (phase != RUNNING) return;
        run.pause(now());
        phase = PAUSED;
        card.cover(true, null);
        refresh();
    }

    private void resume() {
        phase = COMING;
        int ticket = ++asked;
        card.cover(false, () -> {
            if (ticket == asked) go();
        });
        refresh();
    }

    /** With the solution on show, the hint button shows another one. */
    private boolean canChange() {
        return card.solving() && card.solutions() > 1 && (phase == STOPPED || phase == OVER);
    }

    private void hint() {
        if (canChange()) {
            card.another();
            refresh();
            return;
        }
        if (game.run() && !card.seenNext()) run.hint(); // a tile taken back is paid for
        card.hint();
        refresh();
    }

    private boolean canHint() {
        return !card.blank() && !card.solving() && (!game.timed() || phase == RUNNING);
    }

    /** A tile touched at the top of the page: a hint, but the player chooses which. */
    private void take(int tile) {
        if (!canHint()) return;
        header.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (game.run() && !card.seen(tile)) run.hint();
        card.hint(tile);
        refresh();
    }

    private void solution() {
        if (game.run() && phase != BLANK && phase != OVER) { // "Stop"
            blank(true);
            return;
        }
        if (phase == PAUSED) card.cover(false, null);
        if (phase == RUNNING || phase == PAUSED) { // seen before the end: no time
            run = new Run(false);
            phase = STOPPED;
        }
        if (card.solving()) card.clear();
        else card.layAll();
        refresh();
    }

    /** Keeps the card on show, or lets it go. */
    private void keep() {
        if (card.blank()) return;
        boolean on = !keep.isSelected();
        game.keep(card.puzzle(), on);
        keep.set(on, true);
        keep.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        refresh();
    }

    /** Plays one of the player's cards. */
    private void play(Puzzle p) {
        if (game.run()) { // a run chooses its own cards
            game.mode = Game.FREE;
            game.save();
            arrange();
        }
        if (game.timed()) blank(true);
        wanted = p;
        if (!game.timed()) deal();
    }

    private void choose(int level) {
        wanted = null;
        game.level = level;
        game.save();
        if (game.timed()) blank(true);
        else deal();
    }

    // ---- Cards coming and going ----

    /** Waits on a blank card, so that nobody studies the pattern before the clock runs. */
    private void blank(boolean animate) {
        asked++;
        rematch();
        phase = BLANK;
        run = new Run(game.mode == Game.SURVIVAL);
        newRecord = false;
        if (animate) header.shuffle();
        card.show(null, animate, null);
        card.invite(true);
        refresh();
    }

    /** Once a match is won, whatever brings another card starts the next match. */
    private void rematch() {
        if (game.winner() < 0) return;
        game.newMatch();
        for (PlayerView p : players) p.setWon(0);
        title();
    }

    /** 3, 2, 1, card. */
    private void begin() {
        blank(phase != BLANK); // on a blank card the tiles have moved already
        card.invite(false);
        phase = COMING;
        int ticket = asked;
        refresh();
        for (int i = 0; i < 3; i++) {
            int left = 3 - i;
            later.postDelayed(() -> {
                if (ticket != asked) return;
                card.count(left);
                sounds.count(left);
            }, 250 + i * COUNT_MS);
        }
        later.postDelayed(() -> {
            if (ticket == asked) deal();
        }, 250 + 3 * COUNT_MS);
    }

    private void deal() {
        rematch();
        if (phase != COMING) header.shuffle(); // at once, not when the card is ready; the countdown has done it already
        int ticket = ++asked, level = game.run() ? run.level() : game.level;
        boolean any = game.shape == Game.ANY;
        Puzzle mine = wanted;
        wanted = null;
        int shape = game.shape;
        if (game.timed()) phase = COMING;
        else phase = STOPPED;
        worker.execute(() -> {
            Puzzle p = mine != null ? mine : any ? generator.anyShape(level) : generator.next(shape, level);
            runOnUiThread(() -> {
                if (ticket != asked || isDestroyed()) return; // another card was asked for meanwhile
                if (!game.run()) game.saveCard(p);
                card.show(p, true, () -> {
                    if (ticket == asked && game.timed()) go();
                });
                sounds.card();
                refresh();
            });
        });
    }

    private void go() {
        phase = RUNNING;
        shownAt = now();
        run.go(shownAt);
        refresh();
        tick();
    }

    private void tick() {
        if (phase != RUNNING || isDestroyed()) return;
        if (game.mode == Game.SURVIVAL && run.over(now())) {
            over();
            return;
        }
        title();
        header.removeCallbacks(ticking);
        header.postDelayed(ticking, 50);
    }

    private final Runnable ticking = this::tick;

    /** One card done against the clock. */
    private void cardDone() {
        run.pause(now());
        phase = STOPPED;
        next.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        sounds.win();
        if (game.run()) {
            run.card();
            if (run.over(now())) {
                over();
                return;
            }
        }
        refresh();
    }

    private void over() {
        run.pause(now());
        phase = OVER;
        newRecord = game.score(game.mode == Game.SPRINT ? run.used(now()) : run.cards);
        if (game.mode == Game.SURVIVAL) sounds.over();
        refresh();
    }

    // ---- Players ----

    private void give(int who) {
        if (game.winner() >= 0 || game.timed() && phase != RUNNING && phase != PAUSED) return;
        if (phase == PAUSED) card.cover(false, null);
        players[who].performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        run.pause(now());
        game.won[who]++;
        game.save();
        boolean won = game.winner() >= 0;
        if (won || game.timed()) sounds.win();
        phase = STOPPED;
        if (!won && !game.timed()) deal();
        refresh();
    }

    private boolean takeBack(int who) {
        if (game.won[who] == 0) return true;
        game.won[who]--;
        game.save();
        refresh();
        return true;
    }

    // ---- Options ----

    private void openOptions() {
        updater.look();
        pause();
        modeBefore = game.mode;
        shapeBefore = game.shape;
        clockBefore = game.timed();
        options.setCard(card.blank() || phase == PAUSED ? null : card.puzzle());
        options.open();
        listenToBack();
    }

    /** The back gesture closes what lies on the page, from the top one down. */
    private void listenToBack() {
        if (Build.VERSION.SDK_INT < 33 || back != null) return;
        back = this::closeTop;
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, back);
    }

    private boolean closeTop() {
        if (maker.isOpen()) maker.close();
        else if (cards.isOpen()) cards.close();
        else if (options.isOpen()) options.close();
        else return false;
        return true;
    }

    /** Nothing lies on the page any more: the back gesture leaves the app again. */
    private void backLeaves() {
        if (Build.VERSION.SDK_INT >= 33 && back != null) getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(back);
        back = null;
    }

    private void optionsClosed() {
        backLeaves();
        game.save();
        card.setMarks(game.marks);
        header.setMarks(game.marks);
        sounds.on = game.sound;
        boolean mode = game.mode != modeBefore, clock = game.timed() != clockBefore;
        if (mode) game.newMatch();
        if (mode) arrange();
        if (mode || clock || game.shape != shapeBefore) {
            wanted = null;
            if (game.timed()) blank(true);
            else deal();
        }
        refresh();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() { // Android 12 only
        if (!closeTop()) super.onBackPressed();
    }

    /** A small mark beside Options, and the button inside. */
    private void updateFound() {
        if (isDestroyed()) return;
        SpannableString s = new SpannableString(getString(R.string.options) + " \u25CF");
        s.setSpan(new ForegroundColorSpan(Ink.of(Puzzle.M)), s.length() - 1, s.length(), 0);
        more.setText(s);
        more.setContentDescription(getString(R.string.options) + ", " + getString(R.string.update, updater.found()));
        options.showUpdate();
    }

    @Override protected void onStart() {
        super.onStart();
        updater.look();
    }

    /** Out of sight, the clock does not run. */
    @Override protected void onStop() {
        super.onStop();
        pause();
    }

    @Override protected void onDestroy() {
        asked++;
        later.removeCallbacksAndMessages(null);
        worker.shutdownNow();
        sounds.release();
        super.onDestroy();
    }
}
