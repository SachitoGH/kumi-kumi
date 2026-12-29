package com.sachito.kumikumi;

/**
 * The number of a card, to share it: 8 digits at most for a square, 12 for most others. The same on every phone and for good, so nothing
 * here may change. The shapes come one after the other, each with room for all its colourings: those of the list first, then by
 * number of cells every set of cells within 4x4, pushed to the top left.
 */
final class Code {
    private static final int SIDE = 4, COLOURS = 6, FEWEST = Puzzle.TILES.length, MOST = 2 * FEWEST;
    private static final int[] LISTED = {0x777, 0x757, 0x6F6};

    /** The number of a card, or -1 if it is too wide. */
    static long of(Puzzle p) {
        if (p.shape.w > SIDE || p.shape.h > SIDE) return -1;
        int mask = 0;
        long colours = 0;
        for (int i = 0; i < p.shape.n; i++) {
            mask |= 1 << SIDE * p.shape.y[i] + p.shape.x[i];
            colours = COLOURS * colours + p.target[i] - 1;
        }
        long[] start = {0};
        return find(mask, -1, start) < 0 ? -1 : start[0] + colours;
    }

    /** The card with this number, or null if there is none or it cannot be made. */
    static Puzzle card(long code) {
        long[] start = {0};
        int mask = code < 0 ? -1 : find(-1, code, start);
        if (mask < 0) return null;
        Shape shape = shape(mask);
        int[] target = new int[shape.n];
        long colours = code - start[0];
        for (int i = shape.n - 1; i >= 0; i--) {
            target[i] = (int) (colours % COLOURS) + 1;
            colours /= COLOURS;
        }
        return Puzzle.of(shape, target);
    }

    /** In groups of three, as it is read out. */
    static String text(long code) {
        return String.format(java.util.Locale.ROOT, "%,d", code).replace(',', ' ');
    }

    /** Goes through the shapes up to this one, or to the one that has this code. Leaves its first code in start. */
    private static int find(int mask, long code, long[] start) {
        for (int m : LISTED) if (here(m, mask, code, start)) return m;
        for (int n = FEWEST; n <= MOST; n++)
            for (int m = 1; m < 1 << SIDE * SIDE; m++) {
                if (Integer.bitCount(m) != n || (m & 0xF) == 0 || (m & 0x1111) == 0 || listed(m)) continue;
                if (here(m, mask, code, start)) return m;
            }
        return -1;
    }

    private static boolean here(int m, int mask, long code, long[] start) {
        long room = 1;
        for (int i = Integer.bitCount(m); i > 0; i--) room *= COLOURS;
        if (m == mask || code >= start[0] && code < start[0] + room) return true;
        start[0] += room;
        return false;
    }

    private static boolean listed(int mask) {
        for (int m : LISTED) if (m == mask) return true;
        return false;
    }

    private static Shape shape(int mask) {
        int w = 0, h = 0;
        for (int i = 0; i < SIDE * SIDE; i++) if ((mask >> i & 1) != 0) {
            w = Math.max(w, i % SIDE + 1);
            h = i / SIDE + 1;
        }
        String[] rows = new String[h];
        for (int y = 0; y < h; y++) {
            StringBuilder s = new StringBuilder();
            for (int x = 0; x < w; x++) s.append((mask >> SIDE * y + x & 1) != 0 ? '#' : '.');
            rows[y] = s.toString();
        }
        return new Shape(rows);
    }
}
