package com.sachito.kumikumi;

import java.util.Random;

/** Throws the six tiles on a table: anywhere, at any tilt, but never three deep and with no large hole. Lengths in cells. */
final class Scatter {
    /** For each tile the middle, x and y, and the angle in degrees. */
    static final int X = 0, Y = 1, ANGLE = 2;
    private static final int THROWS = 60, TILES = Puzzle.TILES.length;
    private static final float TILT = 28, HALF_WIDE = .5f, NEAR = .92f; // two halves closer than NEAR touch

    /** before: where they lay, or null. They should not land where they were. */
    static float[][] next(Random random, float w, float h, float[][] before) {
        float[][] best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < THROWS; i++) {
            float[][] t = new float[TILES][];
            for (int k = 0; k < TILES; k++) t[k] = one(random, w, h);
            double bad = bad(t, w, h, before);
            if (bad < least) {
                least = bad;
                best = t;
            }
        }
        // Then each tile tries other places, as a hand would push them about.
        for (int i = 0; i < 100 * TILES; i++) {
            int k = i % TILES;
            float[] was = best[k];
            best[k] = one(random, w, h);
            double bad = bad(best, w, h, before);
            if (bad < least) least = bad;
            else best[k] = was;
        }
        return best;
    }

    private static float[] one(Random random, float w, float h) {
        float angle = 90 * random.nextInt(4) + TILT * (2 * random.nextFloat() - 1);
        double r = Math.toRadians(angle), c = Math.abs(Math.cos(r)), s = Math.abs(Math.sin(r));
        float wide = (float) (c + HALF_WIDE * s), high = (float) (s + HALF_WIDE * c); // half the box around it
        return new float[]{between(random, wide, w - wide), between(random, high, h - high), angle};
    }

    private static float between(Random random, float low, float high) {
        return high <= low ? (low + high) / 2 : low + random.nextFloat() * (high - low);
    }

    /** The middle of a half of a tile. */
    static float[] half(float[] tile, int k) {
        double r = Math.toRadians(tile[ANGLE]);
        float side = k == 0 ? -.5f : .5f;
        return new float[]{tile[X] + side * (float) Math.cos(r), tile[Y] + side * (float) Math.sin(r)};
    }

    private static double bad(float[][] t, float w, float h, float[][] before) {
        float[][] halves = new float[2 * TILES][];
        for (int i = 0; i < halves.length; i++) halves[i] = half(t[i / 2], i % 2);
        double bad = 0;
        int touching = 0;
        for (int i = 0; i < halves.length; i++) {
            int on = 0;
            for (int j = 0; j < halves.length; j++) if (i / 2 != j / 2 && far(halves[i], halves[j]) < NEAR) on++;
            touching += on;
            if (on > 1) bad += 6 * (on - 1); // a pile
        }
        for (int i = 0; i < TILES; i++)
            for (int j = 0; j < i; j++) if (far(t[i], t[j]) < .7) bad += 20; // one hides the other
        bad += Math.abs(touching / 2 - 3); // about three mixes on show
        int across = Math.max(2, Math.round(w)), down = Math.max(2, Math.round(h));
        double holes = 0;
        for (int i = 0; i < across; i++)
            for (int j = 0; j < down; j++) {
                float[] spot = {(i + .5f) * w / across, (j + .5f) * h / down};
                double near = 9;
                for (float[] half : halves) near = Math.min(near, far(spot, half));
                holes += near * near;
            }
        bad += 12 * holes / (across * down);
        for (int i = 0; before != null && i < TILES; i++) bad += Math.max(0, 1.2 - far(t[i], before[i]));
        return bad;
    }

    static double far(float[] a, float[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private Scatter() { }
}
