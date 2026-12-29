package com.sachito.kumikumi;

/** Where a card is made by hand: a grid of 4 by 4 to lay the six tiles on, two layers at most. What they cover is the card. */
final class Board {
    static final int SIDE = 4, ALL = Puzzle.TILES.length;
    /** One step in each direction, as the angle of a tile: 0 has its second half to the right, then clockwise. */
    private static final int[] DX = {1, 0, -1, 0}, DY = {0, 1, 0, -1};

    /** For each tile the cells under its two halves, or null. */
    final int[][] at = new int[ALL][];

    static int quarter(int[] cells) {
        for (int q = 0; q < 4; q++) if (step(cells[0], q) == cells[1]) return q;
        throw new IllegalArgumentException();
    }

    /** The next cell in a direction, or -1 outside. */
    private static int step(int cell, int quarter) {
        int x = cell % SIDE + DX[quarter], y = cell / SIDE + DY[quarter];
        return x < 0 || y < 0 || x >= SIDE || y >= SIDE ? -1 : y * SIDE + x;
    }

    private int layers(int cell, int without) {
        int n = 0;
        for (int i = 0; i < ALL; i++) if (i != without && at[i] != null && (at[i][0] == cell || at[i][1] == cell)) n++;
        return n;
    }

    private boolean free(int tile, int a, int b) {
        return a >= 0 && b >= 0 && layers(a, tile) < Puzzle.MAX_LAYERS && layers(b, tile) < Puzzle.MAX_LAYERS;
    }

    /** The free place closest to a point, the middle of the tile, in cells, or null if it is too far. */
    int[] near(int tile, float x, float y, int quarter) {
        int[] best = null;
        double least = .95;
        for (int a = 0; a < SIDE * SIDE; a++) {
            int b = step(a, quarter);
            if (!free(tile, a, b)) continue;
            double far = Math.hypot((a % SIDE + b % SIDE + 1) / 2f - x, (a / SIDE + b / SIDE + 1) / 2f - y);
            if (far >= least) continue;
            least = far;
            best = new int[]{a, b};
        }
        return best;
    }

    /** Turns a laid tile about one of its cells, to the next side where there is room. */
    boolean turn(int tile, int cell) {
        int[] was = at[tile];
        int half = was[1] == cell ? 1 : 0, q = quarter(was);
        for (int i = 1; i < 4; i++) {
            int other = step(was[half], (q + i + 2 * half) % 4);
            int[] now = half == 0 ? new int[]{was[0], other} : new int[]{other, was[1]};
            if (!free(tile, now[0], now[1])) continue;
            at[tile] = now;
            return true;
        }
        return false;
    }

    /** Lays a tile on bare cells, or on any if there is no such place. */
    void lay(int tile) {
        for (int most = 0; most < 2 * Puzzle.MAX_LAYERS; most++)
            for (int q = 0; q < 2; q++)
                for (int a = 0; a < SIDE * SIDE; a++) {
                    int b = step(a, q);
                    if (!free(tile, a, b) || layers(a, tile) + layers(b, tile) > most) continue;
                    at[tile] = new int[]{a, b};
                    return;
                }
    }

    boolean full() {
        for (int[] t : at) if (t == null) return false;
        return true;
    }

    /** The card the six tiles make. */
    Puzzle card() {
        int left = SIDE, right = 0, top = SIDE, bottom = 0;
        for (int[] t : at) for (int c : t) {
            left = Math.min(left, c % SIDE);
            right = Math.max(right, c % SIDE);
            top = Math.min(top, c / SIDE);
            bottom = Math.max(bottom, c / SIDE);
        }
        String[] rows = new String[bottom - top + 1];
        for (int r = 0; r < rows.length; r++) {
            StringBuilder s = new StringBuilder();
            for (int c = left; c <= right; c++) s.append(layers((top + r) * SIDE + c, -1) > 0 ? '#' : '.');
            rows[r] = s.toString();
        }
        Shape shape = new Shape(rows);
        int[][] solution = new int[ALL][2];
        for (int t = 0; t < ALL; t++)
            for (int k = 0; k < 2; k++) solution[t][k] = shape.cellAt(at[t][k] % SIDE - left, at[t][k] / SIDE - top);
        return new Puzzle(shape, solution);
    }
}
