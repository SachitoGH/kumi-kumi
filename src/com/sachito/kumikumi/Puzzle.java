package com.sachito.kumikumi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A theme card: the colour wanted on each cell, and one way to make it with the six tiles. */
final class Puzzle {
    static final int C = 1, M = 2, Y = 4; // violet = C|M, green = C|Y, orange = M|Y
    static final int[][] TILES = {{C, C}, {M, M}, {Y, Y}, {C, M}, {C, Y}, {M, Y}};
    static final int MAX_LAYERS = 2;

    final Shape shape;
    final int[] target;
    /** For each tile, the cells under its first and second colour. */
    final int[][] solution;
    /** How many ways there are to make this card. */
    final int solutions;
    /** Cells of a mixed colour: each asks which two tiles meet there. */
    final int mixes;

    Puzzle(Shape shape, int[][] solution) {
        this(shape, colours(shape, solution), solution);
    }

    /** A card from its colours alone, or null if it cannot be made. */
    static Puzzle of(Shape shape, int[] target) {
        Puzzle p = new Puzzle(shape, target, null);
        return p.solutions == 0 ? null : p;
    }

    private Puzzle(Shape shape, int[] target, int[][] known) {
        this.shape = shape;
        this.target = target;
        Search s = new Search();
        if (known == null) s.all = new ArrayList<>();
        s.run(0);
        solution = known != null ? known : s.found == 0 ? null : s.all.get(0);
        solutions = s.found;
        mixes = mixes(target);
    }

    /** Every way to make this card: the one it was made with, then each time the one that moves the fewest tiles. */
    List<int[][]> ways() {
        Search s = new Search();
        s.all = new ArrayList<>();
        s.run(0);
        List<int[][]> out = new ArrayList<>();
        s.all.removeIf(way -> moved(way, solution) == 0);
        out.add(solution);
        while (!s.all.isEmpty()) {
            int[][] last = out.get(out.size() - 1), near = s.all.get(0);
            for (int[][] way : s.all) if (moved(way, last) < moved(near, last)) near = way;
            s.all.remove(near);
            out.add(near);
        }
        return out;
    }

    /** How many tiles lie elsewhere. */
    private static int moved(int[][] a, int[][] b) {
        int n = 0;
        for (int t = 0; t < TILES.length; t++) if (!same(t, a[t], b[t])) n++;
        return n;
    }

    /** A tile with the same colour twice is the same turned round. */
    static boolean same(int t, int[] a, int[] b) {
        return Arrays.equals(a, b) || TILES[t][0] == TILES[t][1] && a[0] == b[1] && a[1] == b[0];
    }

    /** The same pattern, whatever tiles it was made with. */
    boolean same(Puzzle p) {
        return shape.rows().equals(p.shape.rows()) && Arrays.equals(target, p.target);
    }

    static int[] colours(Shape shape, int[][] solution) {
        int[] out = new int[shape.n];
        for (int t = 0; t < TILES.length; t++)
            for (int k = 0; k < 2; k++) out[solution[t][k]] |= TILES[t][k];
        return out;
    }

    static int mixes(int[] colours) {
        int n = 0;
        for (int c : colours) if (Integer.bitCount(c) == 2) n++;
        return n;
    }

    /** Goes through every arrangement that can still become the target. */
    private final class Search {
        final int[] layers = new int[shape.n], seen = new int[shape.n];
        final int[][] at = new int[TILES.length][];
        int missing, found;
        /** Keeps what it finds, if there is a list. */
        List<int[][]> all;

        Search() {
            for (int colour : target) missing += Integer.bitCount(colour);
        }

        void run(int t) {
            if (t == TILES.length) {
                found++;
                if (all != null) all.add(at.clone());
                return;
            }
            int a = TILES[t][0], b = TILES[t][1];
            for (int[] p : shape.places) {
                int i = p[0], j = p[1];
                if (a == b && i > j) continue; // same tile turned round
                if ((target[i] & a) == 0 || (target[j] & b) == 0) continue;
                if (layers[i] == MAX_LAYERS || layers[j] == MAX_LAYERS) continue;
                int si = seen[i], sj = seen[j], m = missing;
                missing -= Integer.bitCount((si | a) ^ si) + Integer.bitCount((sj | b) ^ sj);
                if (missing <= 2 * (TILES.length - 1 - t) && fits(i, si | a) && fits(j, sj | b)) {
                    layers[i]++; layers[j]++;
                    seen[i] |= a; seen[j] |= b;
                    at[t] = p;
                    run(t + 1);
                    layers[i]--; layers[j]--;
                    seen[i] = si; seen[j] = sj;
                }
                missing = m;
            }
        }

        /** With one more layer on the cell, can it still get all its colours? */
        boolean fits(int cell, int colours) {
            return Integer.bitCount(target[cell] & ~colours) <= MAX_LAYERS - 1 - layers[cell];
        }
    }

    String save() {
        StringBuilder s = new StringBuilder();
        for (int[] p : solution) s.append(p[0]).append(',').append(p[1]).append(' ');
        return s.toString().trim();
    }

    /** Null if the text is not a legal arrangement on this shape. */
    static Puzzle load(Shape shape, String text) {
        try {
            String[] parts = text.split(" ");
            int[][] sol = new int[TILES.length][];
            int[] layers = new int[shape.n];
            for (int t = 0; t < sol.length; t++) {
                String[] ab = parts[t].split(",");
                sol[t] = new int[]{Integer.parseInt(ab[0]), Integer.parseInt(ab[1])};
                boolean legal = false;
                for (int[] p : shape.places) legal |= Arrays.equals(p, sol[t]);
                if (!legal) return null;
                layers[sol[t][0]]++;
                layers[sol[t][1]]++;
            }
            for (int l : layers) if (l < 1 || l > MAX_LAYERS) return null;
            return new Puzzle(shape, sol);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
