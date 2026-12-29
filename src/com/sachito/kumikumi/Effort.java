package com.sachito.kumikumi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How hard a card is, for two players put together.
 * The beginner takes any tile and any place whose colours fit: the tiles laid before the end, wrong ones included.
 * The reader looks for what is forced: a square that sticks out, a colour that only one tile can still bring. They see both layers of a
 * square at once, so they never lay a tile that makes the next one impossible. What costs them time is looking for a forced piece, and
 * guessing when there is none. A card with a single solution can be easy for them, as everything in it is forced.
 * Each number is the exact mean over all the orders they could try.
 */
final class Effort {
    private static final int[][] TILES = Puzzle.TILES;
    private static final int ALL = (1 << TILES.length) - 1, COLOURS = 3;

    private final Shape shape;
    private final int[] target, layers, seen;
    /** For each colour: squares that still miss it, and halves of it on the tiles not laid yet. */
    private final int[] missing = new int[COLOURS], left = new int[COLOURS];
    private final Map<Long, Double> known = new HashMap<>(), read = new HashMap<>();
    /** Whether the last arrangement looked at can be finished. */
    private boolean works;

    final double beginner, reader;
    /** Pieces the reader finds forced on the bare card. */
    final int forced;

    Effort(Shape shape, int[] target) {
        this(shape, target, true);
    }

    private Effort(Shape shape, int[] target, boolean all) {
        this.shape = shape;
        this.target = target;
        layers = new int[shape.n];
        seen = new int[shape.n];
        for (int[] t : TILES) for (int c : t) left[index(c)]++;
        for (int c : target) for (int k = 0; k < COLOURS; k++) missing[k] += c >> k & 1;
        int[] ways = new int[TILES.length + COLOURS * shape.n];
        forced = live(ALL, ways) == null ? 0 : forced(ALL, ways);
        beginner = all ? anyTile(ALL, 0) : 0;
        reader = all ? read(ALL, 0) : 0;
    }

    /** The two together, as a geometric mean: twice as hard for one of them weighs the same, whoever it is. */
    double score() {
        return Math.sqrt(beginner * reader);
    }

    /** The pieces forced at the start, without the slow rest. */
    static int forced(Shape shape, int[] target) {
        return new Effort(shape, target, false).forced;
    }

    /** The reader alone: faster, to sort out the cards worth a full measure. */
    static double reader(Shape shape, int[] target) {
        return new Effort(shape, target, false).read(ALL, 0);
    }

    static double of(Puzzle p) {
        return new Effort(p.shape, p.target).score();
    }

    private static int index(int colour) {
        return colour >> 1; // 1, 2, 4
    }

    /** The colours fit, and the squares can still get the colours they miss. */
    private boolean fits(int t, int[] p) {
        int a = TILES[t][0], b = TILES[t][1];
        return (a != b || p[0] < p[1]) && fits(p[0], a) && fits(p[1], b);
    }

    private boolean fits(int cell, int colour) {
        return (target[cell] & colour) != 0 && layers[cell] < Puzzle.MAX_LAYERS
            && Integer.bitCount(target[cell] & ~(seen[cell] | colour)) < Puzzle.MAX_LAYERS - layers[cell];
    }

    /** Enough of each colour is left for the squares that miss it. */
    private boolean enough() {
        for (int k = 0; k < COLOURS; k++) if (missing[k] > left[k]) return false;
        return true;
    }

    private void put(int cell, int colour) {
        int k = index(colour);
        if ((seen[cell] & colour) == 0) missing[k]--;
        seen[cell] |= colour;
        layers[cell]++;
        left[k]--;
    }

    private void take(int cell, int colour, int before) {
        int k = index(colour);
        seen[cell] = before;
        if ((before & colour) == 0) missing[k]++;
        layers[cell]--;
        left[k]++;
    }

    /** One choice, its ways tried in any order until one works: the mean number of tiles laid. */
    private static final class Tries {
        double wrong, right;
        int good;

        void add(boolean works, double laid) {
            if (works) {
                good++;
                right += laid;
            } else wrong += laid;
        }

        double mean() {
            return good == 0 ? wrong : wrong / (good + 1) + right / good; // a wrong way comes before all the good ones 1 time in good + 1
        }
    }

    /** The beginner. An arrangement that cannot be finished is remembered below zero. */
    private double anyTile(int tiles, long laid) {
        if (tiles == 0) {
            works = missing[0] + missing[1] + missing[2] == 0;
            return 0;
        }
        Double before = known.get(laid);
        if (before != null) {
            works = before >= 0;
            return Math.abs(before);
        }
        double sum = 0;
        boolean any = false;
        for (int t = 0; t < TILES.length; t++) {
            if ((tiles >> t & 1) == 0) continue;
            Tries tries = new Tries();
            for (int i = 0; i < shape.places.length; i++) {
                int[] p = shape.places[i];
                if (!fits(t, p)) continue;
                int s0 = seen[p[0]], s1 = seen[p[1]];
                put(p[0], TILES[t][0]);
                put(p[1], TILES[t][1]);
                double more = 1 + anyTile(tiles & ~(1 << t), laid | (long) (i + 1) << 6 * t);
                tries.add(works, more);
                take(p[1], TILES[t][1], s1);
                take(p[0], TILES[t][0], s0);
            }
            any |= tries.good > 0;
            sum += tries.mean();
        }
        double mean = sum / Integer.bitCount(tiles);
        known.put(laid, any ? mean : -mean - 1e-9);
        works = any;
        return mean;
    }

    // The reader. A choice is a tile to lay, or a colour that a square still misses; its ways are {tile, first square, second square}.

    private int choice(int cell, int colour) {
        return TILES.length + COLOURS * cell + index(colour);
    }

    private boolean open(int choice, int tiles) {
        if (choice < TILES.length) return (tiles >> choice & 1) != 0;
        int cell = (choice - TILES.length) / COLOURS;
        return ((target[cell] & ~seen[cell]) >> (choice - TILES.length) % COLOURS & 1) != 0;
    }

    private void lay(int[] way) {
        put(way[1], TILES[way[0]][0]);
        put(way[2], TILES[way[0]][1]);
    }

    private void lift(int[] way, int before1, int before2) {
        take(way[2], TILES[way[0]][1], before2);
        take(way[1], TILES[way[0]][0], before1);
    }

    /** Counts the ways of each choice. False if one has none left. */
    private boolean count(List<int[]> all, int tiles, int[] ways) {
        Arrays.fill(ways, 0);
        for (int[] w : all) {
            ways[w[0]]++;
            ways[choice(w[1], TILES[w[0]][0])]++;
            ways[choice(w[2], TILES[w[0]][1])]++;
        }
        for (int c = 0; c < ways.length; c++) if (ways[c] == 0 && open(c, tiles)) return false;
        return true;
    }

    /** Every way that fits and leaves enough of each colour, or null if some choice has none. */
    private List<int[]> fitting(int tiles, int[] ways) {
        List<int[]> out = new ArrayList<>();
        for (int t = 0; t < TILES.length; t++) {
            if ((tiles >> t & 1) == 0) continue;
            for (int[] p : shape.places) {
                if (!fits(t, p)) continue;
                int[] way = {t, p[0], p[1]};
                int s0 = seen[p[0]], s1 = seen[p[1]];
                lay(way);
                if (enough()) out.add(way);
                lift(way, s0, s1);
            }
        }
        return count(out, tiles, ways) ? out : null;
    }

    /** Without the ways that leave something impossible right after. */
    private List<int[]> live(int tiles, int[] ways) {
        List<int[]> all = fitting(tiles, ways);
        if (all == null) return null;
        int[] after = new int[ways.length];
        List<int[]> out = new ArrayList<>();
        for (int[] w : all) {
            int rest = tiles & ~(1 << w[0]), s0 = seen[w[1]], s1 = seen[w[2]];
            lay(w);
            if (rest == 0 || fitting(rest, after) != null) out.add(w);
            lift(w, s0, s1);
        }
        return count(out, tiles, ways) ? out : null;
    }

    private int forced(int tiles, int[] ways) {
        int n = 0;
        for (int c = 0; c < ways.length; c++) if (ways[c] == 1 && open(c, tiles)) n++;
        return n;
    }

    /** Tiles laid, and choices looked at before a forced one is met. laid: the ways taken so far. */
    private double read(int tiles, long laid) {
        works = tiles == 0;
        if (works) return 0;
        Double before = read.get(laid);
        if (before != null) {
            works = before >= 0;
            return Math.abs(before);
        }
        int[] ways = new int[TILES.length + COLOURS * shape.n];
        List<int[]> all = live(tiles, ways);
        if (all == null) return 0;
        int fewest = Integer.MAX_VALUE, choices = 0;
        for (int c = 0; c < ways.length; c++) {
            if (!open(c, tiles)) continue;
            choices++;
            fewest = Math.min(fewest, ways[c]);
        }
        double[] cost = new double[all.size()];
        boolean[] good = new boolean[cost.length];
        for (int i = 0; i < cost.length; i++) {
            int[] w = all.get(i);
            int a = choice(w[1], TILES[w[0]][0]), b = choice(w[2], TILES[w[0]][1]);
            if (ways[w[0]] != fewest && ways[a] != fewest && ways[b] != fewest) continue;
            int s0 = seen[w[1]], s1 = seen[w[2]];
            lay(w);
            // Squares in order: a tile with twice the same colour has one name only.
            cost[i] = 1 + read(tiles & ~(1 << w[0]), laid | (long) (1 + w[1] * shape.n + w[2]) << 8 * w[0]);
            good[i] = works;
            lift(w, s0, s1);
        }
        int forced = forced(tiles, ways), equal = 0;
        double sum = 0;
        boolean any = false;
        // Choices with as few ways are as likely to be taken: a card must not be harder once turned.
        for (int c = 0; c < ways.length; c++) {
            if (ways[c] != fewest || !open(c, tiles)) continue;
            Tries tries = new Tries();
            for (int i = 0; i < cost.length; i++) {
                int[] w = all.get(i);
                if (c == w[0] || c == choice(w[1], TILES[w[0]][0]) || c == choice(w[2], TILES[w[0]][1])) tries.add(good[i], cost[i]);
            }
            double look = (double) (choices - forced) / (forced + 1);
            // Nothing forced: the less a guess can go wrong, the sooner one stops looking.
            if (forced == 0) look *= 1 - tries.good / 2. / fewest;
            sum += look + tries.mean();
            equal++;
            any |= tries.good > 0;
        }
        works = any;
        read.put(laid, any ? sum / equal : -sum / equal - 1e-9);
        return sum / equal;
    }
}
