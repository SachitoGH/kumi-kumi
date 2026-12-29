package com.sachito.kumikumi;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

import java.util.Arrays;
import java.util.List;

/**
 * The theme card. A new pattern grows as octagons, already in their final colour: nothing on the way may hint at the tiles.
 * The tiles come from the top of the page and go back there. The solution lays them one by one; then touching a cell takes its two tiles apart.
 * Hints lay them one at a time; touching one takes it back. Against the clock the card is also the button that starts and
 * pauses: it then shows a play sign, and paper hides the pattern during a pause.
 */
final class CardView extends View {
    private static final PathInterpolator EASE = new PathInterpolator(.35f, 0, .15f, 1);
    private static final float STAGGER = .55f; // tile lengths between two tiles of the solution
    private static final int LAY_MS = 960, LIFT_MS = 520, CLEAR_MS = 320, SLIDE_MS = 900;
    private static final int ALL = Puzzle.TILES.length;
    private static final float LANDED = .62f; // the tile has all but reached its place: its sound must be heard

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line, mark;
    private final Path path = new Path();
    private final float dp;
    private Puzzle puzzle, old;
    /** Every way to make the card, the one asked for, and where the tiles are laid: the same but for a moment. */
    private List<int[][]> ways;
    private int way;
    private int[][] solution;
    private float printed = 1;
    /** How far each tile of the solution is on its way to its place: 0 at the top of the page, 1 there. */
    private final float[] laid = new float[ALL], start = new float[ALL];
    /** Tiles of a card that is gone, on their way back: where they lay. Null for the others. */
    private final float[][] left = new float[ALL][];
    /** Tiles sliding from one solution to the next: where they lay, and how far they are. */
    private final float[][] before = new float[ALL][];
    private float slid = 1;
    private boolean marks;
    /** running: the card, or the countdown. laying: tiles between the page and the card. moving: two tiles taken apart. */
    private Animator running, moving, laying, sliding;
    private final HeaderView header;
    private int picked = -1;
    private float apart;
    private Runnable onPick, onLift;
    /** Tiles of the solution laid, or on their way. */
    private final boolean[] on = new boolean[ALL];
    /** Tiles given as a hint on this card, even if taken back since. */
    private final boolean[] seen = new boolean[ALL];
    private int touching = -1;
    private boolean pressed;
    /** Paused: paper covers the pattern. veil and sign (the play sign) go from 0 to 1. */
    private boolean covered;
    private float veil, sign;
    private Animator veiling;
    private Runnable onTap;
    private int count; // 3, 2, 1 before a card, or 0
    private float counted;
    private final Paint digits = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Sounds sounds;
    private float side, cell, x0, y0;
    private Tiles tiles;

    CardView(Context c, Sounds sounds, HeaderView header) {
        super(c);
        this.header = header;
        this.sounds = sounds;
        dp = getResources().getDisplayMetrics().density;
        line = Ink.line(1.4f * dp);
        mark = Ink.line(1);
        tiles = new Tiles(1.4f * dp);
        digits.setTypeface(getResources().getFont(R.font.krona_one));
        digits.setTextAlign(Paint.Align.CENTER);
        digits.setColor(Ink.LINE);
    }

    /** next is null for a blank card. then runs once the pattern can be read, unless something else came first. */
    void show(Puzzle next, boolean animate, Runnable then) {
        boolean back = false;
        for (int i = 0; i < ALL; i++) {
            if (laid[i] == 0) continue;
            left[i] = place(i);
            back = true;
        }
        slid = 1;
        if (sliding != null) sliding.cancel();
        old = puzzle;
        puzzle = next;
        solution = next == null ? null : next.solution;
        ways = null;
        way = 0;
        Arrays.fill(on, false);
        Arrays.fill(seen, false);
        count = 0;
        covered = false;
        veil = 0;
        if (veiling != null) veiling.cancel();
        if (next != null) sign = 0;
        drop();
        setContentDescription(describe(getContext(), puzzle == null ? null : puzzle.shape, puzzle == null ? null : puzzle.target));
        place();
        if (running != null) running.cancel();
        printed = animate ? 0 : 1;
        invalidate();
        if (back) travel(new float[ALL], LIFT_MS);
        if (animate) running = run(0, 1, 1000, v -> printed = v, then);
        else if (then != null) then.run();
    }

    /** Lays every tile of the solution. */
    void layAll() {
        float[] wait = new float[ALL];
        for (int i = 0, late = 0; i < ALL; i++) {
            if (!on[i]) wait[i] = STAGGER * LAY_MS * late++; // those already there, or on their way, do not wait
            on[i] = true;
        }
        move(wait, LIFT_MS);
    }

    /** Shows the next solution: only the tiles that lie elsewhere slide to their new place. */
    void another() {
        if (!solving() || ways().size() < 2) return;
        drop();
        for (int i = 0; i < ALL; i++) before[i] = place(i);
        way = (way + 1) % ways.size();
        solution = ways.get(way);
        if (sliding != null) sliding.cancel();
        slid = 0;
        sounds.wake();
        float cue = cue(SLIDE_MS);
        sliding = run(0, 1, SLIDE_MS, v -> {
            if (slid < cue && v >= cue) sounds.tile(ALL - 1);
            slid = v;
        }, null);
    }

    /** Which solution is on show, from 0. */
    int way() {
        return way;
    }

    private List<int[][]> ways() {
        if (ways == null) ways = puzzle.ways();
        return ways;
    }

    /** How many solutions the card has. */
    int solutions() {
        return puzzle == null ? 0 : puzzle.solutions;
    }

    /** Takes them all back, the last one first. */
    void clear() {
        float[] wait = new float[ALL];
        for (int i = 0; i < ALL; i++) wait[i] = STAGGER * CLEAR_MS * (ALL - 1 - i);
        Arrays.fill(on, false);
        move(wait, CLEAR_MS);
    }

    /** Lays the next tile. One taken back comes first, so that the order never changes. */
    void hint() {
        hint(next());
    }

    /** Lays a tile of the player's choice. */
    void hint(int tile) {
        if (tile < 0 || on[tile]) return;
        on[tile] = seen[tile] = true;
        move(new float[ALL], LIFT_MS);
    }

    /** The next hint is one the player took back. */
    boolean seenNext() {
        int next = next();
        return next >= 0 && seen(next);
    }

    boolean seen(int tile) {
        return seen[tile];
    }

    private int next() {
        for (int i = 0; i < ALL; i++) if (!on[i]) return i;
        return -1;
    }

    /** The hint lying on a cell, the upper one if there are two, or -1. */
    private int upper(int at) {
        for (int i = ALL - 1; i >= 0; i--)
            if (on[i] && (solution[i][0] == at || solution[i][1] == at)) return i;
        return -1;
    }

    private void lift(int i) {
        on[i] = false;
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        move(new float[ALL], LIFT_MS);
        if (onLift != null) onLift.run();
    }

    /** Every tile goes where it belongs from where it is, after its wait. */
    private void move(float[] wait, int away) {
        if (puzzle == null) return;
        printed = 1;
        drop();
        if (running != null) running.cancel();
        travel(wait, away);
    }

    private void travel(float[] wait, int away) {
        if (laying != null) laying.cancel();
        for (int i = 0; i < ALL; i++)
            if (on[i] && left[i] != null) { // wanted again before it was home
                left[i] = null;
                laid[i] = 0;
            }
        System.arraycopy(laid, 0, start, 0, ALL);
        float all = 0;
        for (int i = 0; i < ALL; i++) all = Math.max(all, wait[i] + (on[i] ? LAY_MS : away));
        float cue = cue(LAY_MS);
        for (int i = 0; i < ALL; i++)
            if (on[i] && laid[i] < cue) {
                sounds.wake();
                break;
            }
        laying = run(0, all, Math.round(all), v -> {
            for (int i = 0; i < ALL; i++) {
                float was = laid[i], way = within((v - wait[i]) / (on[i] ? LAY_MS : away));
                laid[i] = on[i] ? Math.min(1, start[i] + way) : Math.max(0, start[i] - way);
                if (laid[i] == 0) left[i] = null;
                header.take(i, laid[i] > 0);
                if (on[i] && was < cue && laid[i] >= cue) sounds.tile(past(cue) - 1); // the first tile has the first note, whichever it is
            }
        }, null);
    }

    /** When to ask for the sound of a tile that takes this long: earlier than it lands, by the time the sound needs to be heard. */
    private float cue(int ms) {
        return Math.max(.01f, LANDED - (float) sounds.lag() / ms);
    }

    private int past(float cue) {
        int n = 0;
        for (int i = 0; i < ALL; i++) if (on[i] && laid[i] >= cue) n++;
        return n;
    }

    private static float within(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /** Some tiles are laid, but not all. */
    boolean hinted() {
        for (boolean b : on) if (b) return !solving();
        return false;
    }

    boolean solving() {
        for (boolean b : on) if (!b) return false;
        return true;
    }

    Puzzle puzzle() {
        return puzzle;
    }

    boolean blank() {
        return puzzle == null;
    }

    /** Asks for a touch, on the blank card, or no longer. */
    void invite(boolean on) {
        veil(0, on ? 1 : 0, null);
    }

    /** Hides the pattern under a play sign, or shows it again; then runs once it can be read. */
    void cover(boolean on, Runnable then) {
        covered = on;
        drop();
        veil(on ? 1 : 0, on ? 1 : 0, then);
    }

    private void veil(float paper, float play, Runnable then) {
        if (veiling != null) veiling.cancel();
        float paper0 = veil, play0 = sign;
        veiling = run(0, 1, 340, v -> {
            float p = EASE.getInterpolation(v);
            veil = paper0 + (paper - paper0) * p;
            sign = play0 + (play - play0) * p;
        }, then);
    }

    /** Runs when the card is touched as a button: anywhere but on a hint or a solution. */
    void setOnTap(Runnable r) {
        onTap = r;
    }

    @Override public boolean performClick() {
        super.performClick();
        if (onTap != null) onTap.run();
        return true;
    }

    /** Shows 3, 2 or 1 on the blank card. */
    void count(int n) {
        count = n;
        if (veiling != null) veiling.cancel();
        sign = 0;
        running = run(0, 1, 420, v -> counted = v, null);
    }

    void setMarks(boolean on) {
        marks = on;
        invalidate();
    }

    /** Runs when a cell is touched to take its tiles apart. */
    void setOnPick(Runnable r) {
        onPick = r;
    }

    /** Runs when a hint is touched to take it back. */
    void setOnLift(Runnable r) {
        onLift = r;
    }

    private void drop() {
        if (moving != null) moving.cancel();
        picked = -1;
        apart = 0;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        boolean plain = puzzle == null || covered || !solving();
        if (plain) {
            int now = puzzle == null || covered || printed < 1 || !hinted() ? -1 : cellAt(e);
            if (now >= 0 && upper(now) < 0) now = -1;
            if (action == MotionEvent.ACTION_DOWN) {
                touching = now;
                pressed = true;
            } else if (action == MotionEvent.ACTION_CANCEL) pressed = false;
            else if (action == MotionEvent.ACTION_UP && pressed) {
                pressed = false;
                boolean inside = e.getX() >= 0 && e.getX() < getWidth() && e.getY() >= 0 && e.getY() < getHeight();
                if (now != touching || !inside) return true;
                if (now >= 0) lift(upper(now));
                else performClick();
            }
            return true;
        }
        for (float v : laid) if (v < .999f) return false;
        if (slid < 1) return false;
        if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_MOVE) return true;
        int at = cellAt(e);
        if (action == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            pick(at == picked ? -1 : at); // the same cell again puts the tiles back
        } else if (at >= 0 && at != picked && apart > .5f) pick(at); // sliding from cell to cell
        return true;
    }

    private int cellAt(MotionEvent e) {
        for (int i = 0; i < puzzle.shape.n; i++)
            if (e.getX() >= x(i) && e.getX() < x(i) + cell && e.getY() >= y(i) && e.getY() < y(i) + cell) return i;
        return -1;
    }

    private void pick(int next) {
        if (next < 0 && picked < 0) return;
        if (moving != null) moving.cancel();
        if (next >= 0) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if (onPick != null) onPick.run();
            // The next pair starts from its place; the last one is already fading.
            picked = next;
            apart = 0;
        }
        ValueAnimator a = ValueAnimator.ofFloat(apart, next < 0 ? 0 : 1).setDuration(next < 0 ? 300 : 480);
        a.setInterpolator(EASE);
        a.addUpdateListener(v -> {
            apart = (float) v.getAnimatedValue();
            if (next < 0 && apart == 0) picked = -1;
            invalidate();
        });
        moving = a;
        a.start();
    }

    private interface Step {
        void at(float value);
    }

    private Animator run(float from, float to, int ms, Step step, Runnable then) {
        ValueAnimator a = ValueAnimator.ofFloat(from, to).setDuration(ms);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(v -> {
            step.at((float) v.getAnimatedValue());
            invalidate();
        });
        a.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override public void onAnimationCancel(Animator x) {
                cancelled = true;
            }

            @Override public void onAnimationEnd(Animator x) {
                if (!cancelled && then != null) then.run();
            }
        });
        a.start();
        return a;
    }

    /** The card in words, for a screen reader. */
    static String describe(Context c, Shape p, int[] target) {
        StringBuilder s = new StringBuilder(c.getString(R.string.card));
        int[] names = {0, R.string.cyan, R.string.magenta, R.string.violet, R.string.yellow, R.string.green, R.string.orange};
        if (p == null) return s.append(". ").append(c.getString(R.string.blank)).toString();
        for (int i = 0; i < p.n; i++) {
            boolean first = i == 0 || p.y[i] != p.y[i - 1];
            if (first) s.append(". ").append(c.getString(R.string.row, p.y[i] + 1)).append(": ");
            else s.append(", ");
            if (first ? p.x[i] > 0 : p.x[i] != p.x[i - 1] + 1) s.append(c.getString(R.string.gap)).append(", ");
            s.append(c.getString(names[target[i]]));
        }
        return s.toString();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        side = Math.min(w, h) - line.getStrokeWidth();
        place();
    }

    private void place() {
        if (puzzle == null || side == 0) return;
        measure(puzzle.shape);
    }

    /** Whole pixels, so that no seam shows between two cells of the same colour. */
    private void measure(Shape s) {
        cell = (float) Math.floor(side * .91f / Math.max(3, Math.max(s.w, s.h)));
        x0 = Math.round((getWidth() - cell * s.w) / 2);
        y0 = Math.round((side + line.getStrokeWidth() - cell * s.h) / 2);
        mark.setStrokeWidth(cell * .035f);
    }

    @Override protected void onDraw(Canvas canvas) {
        float l = (getWidth() - side) / 2, t = line.getStrokeWidth() / 2, round = 12 * dp;
        fill.setColor(Ink.PAPER);
        canvas.drawRoundRect(l, t, l + side, t + side, round, round, fill);
        canvas.save();
        canvas.clipRect(l, t, l + side, t + side);
        if (printed < 1 && old != null) {
            measure(old.shape);
            leaving(canvas);
        }
        if (puzzle != null) {
            measure(puzzle.shape);
            if (printed < 1) growing(canvas);
            else flat(canvas);
        }
        canvas.restore();
        canvas.drawRoundRect(l, t, l + side, t + side, round, round, line);
        if (puzzle == null && count > 0) {
            float r = side * .2f * EASE.getInterpolation(counted), x = l + side / 2, y = t + side / 2;
            Ink.octagon(path, x, y, r);
            fill.setColor(Ink.of(count == 3 ? Puzzle.C : count == 2 ? Puzzle.M : Puzzle.Y));
            canvas.drawPath(path, fill);
            digits.setTextSize(r * .95f);
            canvas.drawText("" + count, x, y + r * .34f, digits);
        }
        if (veil < 1) tiles(canvas);
        if (veil > 0) {
            fill.setColor(Ink.PAPER);
            fill.setAlpha(Math.round(255 * veil));
            canvas.drawRoundRect(l, t, l + side, t + side, round, round, fill);
            fill.setAlpha(255);
            canvas.drawRoundRect(l, t, l + side, t + side, round, round, line);
        }
        if (sign > 0) sign(canvas, l + side / 2, t + side / 2, side * .2f * sign);
    }

    /** A play sign on two octagons, not quite lined up, like the big button. */
    private void sign(Canvas canvas, float x, float y, float r) {
        float o = r * .05f;
        Path under = new Path();
        Ink.octagon(under, x + o, y - o, r);
        Ink.octagon(path, x - o, y + o, r);
        fill.setColor(Ink.of(Puzzle.Y));
        canvas.drawPath(under, fill);
        fill.setColor(Ink.of(Puzzle.M));
        canvas.drawPath(path, fill);
        path.op(under, Path.Op.INTERSECT);
        fill.setColor(Ink.of(Puzzle.M | Puzzle.Y));
        canvas.drawPath(path, fill);
        path.rewind();
        path.moveTo(x - r * .24f, y - r * .4f);
        path.lineTo(x + r * .44f, y);
        path.lineTo(x - r * .24f, y + r * .4f);
        path.close();
        fill.setColor(Ink.LINE);
        canvas.drawPath(path, fill);
    }

    private float x(int i) {
        return x0 + puzzle.shape.x[i] * cell;
    }

    private float y(int i) {
        return y0 + puzzle.shape.y[i] * cell;
    }

    private void flat(Canvas canvas) {
        for (int i = 0; i < puzzle.shape.n; i++) {
            float under = 0; // how far a tile has come over this cell
            for (int k = 0; k < ALL; k++)
                if (left[k] == null && (solution[k][0] == i || solution[k][1] == i))
                    under = Math.max(under, laid[k]);
            fill.setColor(Ink.mix(Ink.of(puzzle.target[i]), Ink.PAPER, under * .84f));
            canvas.drawRect(x(i), y(i), x(i) + cell, y(i) + cell, fill);
            if (marks) mark(canvas, i, Math.round(255 * (1 - under))); // a tile brings its own
        }
    }

    private void mark(Canvas canvas, int i, int alpha) {
        mark.setAlpha(alpha);
        Ink.marks(canvas, mark, puzzle.target[i], x(i) + cell / 2, y(i) + cell / 2, cell * .15f);
    }

    /** The old pattern: each cell shrinks into an octagon and is gone. */
    private void leaving(Canvas canvas) {
        float p = printed / .3f;
        if (p >= 1) return;
        float r = cell / 2 * (1 - EASE.getInterpolation(p)), cut = r * .5858f * Math.min(1, p * 4);
        for (int i = 0; i < old.shape.n; i++) {
            float x = x0 + (old.shape.x[i] + .5f) * cell, y = y0 + (old.shape.y[i] + .5f) * cell;
            Ink.chamfered(path, x - r, y - r, x + r, y + r, cut);
            fill.setColor(Ink.of(old.target[i]));
            canvas.drawPath(path, fill);
        }
    }

    /** The new pattern: octagons that grow, a little later towards the bottom right, until they fill their cells. */
    private void growing(Canvas canvas) {
        Shape s = puzzle.shape;
        for (int i = 0; i < s.n; i++) {
            float late = (s.x[i] + s.y[i]) / (float) (s.w + s.h - 2) * .22f;
            float p = Math.max(0, Math.min(1, (printed - .22f - late) / .56f));
            if (p == 0) continue;
            float r = cell / 2 * EASE.getInterpolation(Math.min(1, p / .8f)), cx = x(i) + cell / 2, cy = y(i) + cell / 2;
            Ink.chamfered(path, cx - r, cy - r, cx + r, cy + r, r * .5858f * Math.min(1, (1 - p) / .35f));
            fill.setColor(Ink.of(puzzle.target[i]));
            canvas.drawPath(path, fill);
        }
        for (int i = 0; marks && printed > .85f && i < s.n; i++) mark(canvas, i, Math.round((printed - .85f) / .15f * 255));
    }

    /** Where a tile lies on the card: middle, angle and size of its cells, as HeaderView.pose. */
    private float[] place(int i) {
        if (left[i] != null) return left[i];
        int a = solution[i][0], b = solution[i][1];
        float ax = x(a), ay = y(a), bx = x(b), by = y(b);
        float angle = ax != bx ? bx > ax ? 0 : 180 : by > ay ? 90 : 270;
        float[] there = {(ax + bx + cell) / 2, (ay + by + cell) / 2, angle, cell};
        return slid < 1 ? between(i, before[i], there, EASE.getInterpolation(slid)) : there;
    }

    private static float[] between(int tile, float[] a, float[] b, float p) {
        float[] out = new float[4];
        for (int k = 0; k < 4; k++) out[k] = a[k] + (b[k] - a[k]) * p;
        // The short way round; a tile with the same colour twice is the same upside down.
        float round = (float) Math.IEEEremainder(b[2] - a[2], Puzzle.TILES[tile][0] == Puzzle.TILES[tile][1] ? 180 : 360);
        out[2] = p == 1 ? b[2] : a[2] + round * p;
        return out;
    }

    private void tiles(Canvas canvas) {
        tiles.clear();
        for (int i = 0; i < ALL; i++) {
            if (laid[i] == 0) continue;
            float[] p = place(i), home = header.pose(i);
            if (laid[i] < 1 && home != null) {
                home[0] += header.getLeft() - getLeft();
                home[1] += header.getTop() - getTop();
                p = between(i, home, p, EASE.getInterpolation(laid[i]));
            }
            tiles.add(p[3], p[0], p[1], p[2], Puzzle.TILES[i][0], Puzzle.TILES[i][1]);
        }
        if (picked < 0 || apart == 0) {
            tiles.draw(canvas, marks);
            return;
        }
        canvas.saveLayerAlpha(null, Math.round(255 * (1 - .86f * apart)));
        tiles.draw(canvas, marks);
        canvas.restore();
        takeApart(canvas);
    }

    /** The tiles of the picked cell: one stays where it is, the other slides off it. */
    private void takeApart(Canvas canvas) {
        int still = -1, moved = -1;
        for (int i = 0; i < ALL; i++)
            if (solution[i][0] == picked || solution[i][1] == picked) {
                if (still < 0) still = i;
                else moved = i;
            }
        tiles.clear();
        if (moved < 0) put(still, 0, 0);
        else {
            int[] way = puzzle.shape.slideOff(solution[moved], solution[still]);
            int[] back = puzzle.shape.slideOff(solution[still], solution[moved]);
            if (way == null || back != null && length(back) < length(way)) { // the other one has a shorter way
                int t = still;
                still = moved;
                moved = t;
                way = back;
            }
            put(still, 0, 0);
            put(moved, way[0] * apart, way[1] * apart);
        }
        // Fades in over its ghost, so that nothing jumps when the cell is touched.
        canvas.saveLayerAlpha(null, Math.round(255 * Math.min(1, apart * 5)));
        tiles.draw(canvas, marks);
        canvas.restore();
    }

    private static int length(int[] way) {
        return Math.abs(way[0]) + Math.abs(way[1]);
    }

    private void put(int t, float dx, float dy) {
        int a = solution[t][0], b = solution[t][1];
        float ox = (dx + .5f) * cell, oy = (dy + .5f) * cell;
        tiles.add(cell, x(a) + ox, y(a) + oy, Puzzle.TILES[t][0], x(b) + ox, y(b) + oy, Puzzle.TILES[t][1]);
    }
}
