package com.sachito.kumikumi;

import java.util.Arrays;

/** Every card that can be made on a shape, to tell what is still possible while one is painted. */
final class Patterns {
    /** Three bits a cell, the first cell lowest. */
    private static final int BITS = 3;

    final Shape shape;
    private long[] all = new long[1 << 12];
    private int size;

    Patterns(Shape shape) {
        this.shape = shape;
        if (shape.n >= Puzzle.TILES.length && shape.n <= 2 * Puzzle.TILES.length) lay(0, new int[shape.n], 0, shape.n);
        pack();
    }

    int size() {
        return size;
    }

    /** The colours of one of them. */
    int[] card(int k) {
        return colours(all[k]);
    }

    private void lay(int t, int[] layers, long seen, int bare) {
        int left = Puzzle.TILES.length - t;
        if (bare > 2 * left) return;
        if (left == 0) {
            if (size == all.length) {
                pack(); // many ways make the same card
                if (size > all.length / 2) all = Arrays.copyOf(all, 2 * all.length);
            }
            all[size++] = seen;
            return;
        }
        long a = Puzzle.TILES[t][0], b = Puzzle.TILES[t][1];
        for (int[] p : shape.places) {
            int i = p[0], j = p[1];
            if (a == b && i > j || layers[i] == Puzzle.MAX_LAYERS || layers[j] == Puzzle.MAX_LAYERS) continue;
            int now = bare - (layers[i] == 0 ? 1 : 0) - (layers[j] == 0 ? 1 : 0);
            layers[i]++;
            layers[j]++;
            lay(t + 1, layers, seen | a << BITS * i | b << BITS * j, now);
            layers[i]--;
            layers[j]--;
        }
    }

    /** Sorts, and drops what is there twice. */
    private void pack() {
        Arrays.sort(all, 0, size);
        int n = 0;
        for (int i = 0; i < size; i++) if (i == 0 || all[i] != all[i - 1]) all[n++] = all[i];
        size = n;
    }

    /** What is left once some cells have their colour. */
    static final class Left {
        /** How many cards, and the first of them. */
        int count;
        final int[][] first;
        /** For each cell the colours it can still take, as bits: 1 << colour. */
        final int[] can;

        private Left(int most, int cells) {
            first = new int[most][];
            can = new int[cells];
        }
    }

    /** painted: the colour of each cell, 0 for none yet. most: how many cards to give in full. */
    Left left(int[] painted, int most) {
        long mask = 0, want = 0;
        for (int i = 0; i < painted.length; i++)
            if (painted[i] != 0) {
                mask |= 7L << BITS * i;
                want |= (long) painted[i] << BITS * i;
            }
        Left out = new Left(most, shape.n);
        for (int k = 0; k < size; k++) {
            long p = all[k];
            if ((p & mask) != want) continue;
            if (out.count < most) out.first[out.count] = colours(p);
            out.count++;
            for (int i = 0; i < shape.n; i++) out.can[i] |= 1 << (p >> BITS * i & 7);
        }
        return out;
    }

    /** The n-th card left. */
    int[] pick(int[] painted, int n) {
        for (int k = 0; k < size; k++) {
            int[] p = colours(all[k]);
            boolean fits = true;
            for (int i = 0; i < p.length; i++) fits &= painted[i] == 0 || painted[i] == p[i];
            if (fits && n-- == 0) return p;
        }
        return null;
    }

    private int[] colours(long p) {
        int[] out = new int[shape.n];
        for (int i = 0; i < out.length; i++) out[i] = (int) (p >> BITS * i & 7);
        return out;
    }
}
