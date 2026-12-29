package com.sachito.kumikumi;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The outline of a theme card: any set of cells on a grid, 6 to 12 of them. */
final class Shape {
    static final Shape SQUARE = new Shape("###", "###", "###");
    /** The shapes on offer besides random ones. Their place in the list is saved on the phone: add new ones at the end. */
    static final Shape[] ALL = {
        SQUARE,
        new Shape("###", "#.#", "###"),               // ring
        new Shape(".##.", "####", ".##."),            // cross
    };

    final int w, h, n;
    /** Column and row of each cell. */
    final int[] x, y;
    /** Every way to lay a tile: pairs of neighbouring cells, in both directions. */
    final int[][] places;

    private static final int WIDEST = 4;

    /** A shape of 8 to 10 cells in one piece, up to 4 by 4. It may have long arms, or be impossible to cover. */
    static Shape random(Random random) {
        boolean[][] on = new boolean[2 * 11 + 1][2 * 11 + 1];
        int[] cx = new int[11], cy = new int[11];
        int left = 11, right = 11, top = 11, bottom = 11, count = 1, wanted = 8 + random.nextInt(3);
        cx[0] = cy[0] = 11;
        on[11][11] = true;
        while (count < wanted) {
            int from = random.nextInt(count), d = random.nextInt(4);
            int x = cx[from] + (d == 0 ? 1 : d == 1 ? -1 : 0), y = cy[from] + (d == 2 ? 1 : d == 3 ? -1 : 0);
            if (Math.max(right, x) - Math.min(left, x) >= WIDEST || Math.max(bottom, y) - Math.min(top, y) >= WIDEST || on[y][x]) continue;
            on[y][x] = true;
            cx[count] = x;
            cy[count++] = y;
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
        }
        String[] rows = new String[bottom - top + 1];
        for (int r = 0; r < rows.length; r++) {
            StringBuilder s = new StringBuilder();
            for (int x = left; x <= right; x++) s.append(on[top + r][x] ? '#' : '.');
            rows[r] = s.toString();
        }
        return new Shape(rows);
    }

    /** The rows, separated by '/': how the shape of a card is saved. */
    String rows() {
        StringBuilder s = new StringBuilder();
        for (int r = 0; r < h; r++) {
            if (r > 0) s.append('/');
            for (int i = 0; i < w; i++) s.append(cellAt(i, r) >= 0 ? '#' : '.');
        }
        return s.toString();
    }

    /** Cells with a single neighbour: only one way to lay a tile there, which makes a card easy, and arms look messy. */
    int ends() {
        int[] neighbours = new int[n];
        for (int[] p : places) neighbours[p[0]]++;
        int ends = 0;
        for (int v : neighbours) if (v == 1) ends++;
        return ends;
    }

    /**
     * The shortest straight way for a tile to slide off another one, as {right, down} in whole cells, or null if every way
     * leaves the grid.
     */
    int[] slideOff(int[] tile, int[] other) {
        int[] best = null;
        int shortest = Integer.MAX_VALUE;
        for (int d = 0; d < 4; d++) {
            boolean across = d < 2;
            int[] v = across ? x : y;
            int from = Math.min(v[tile[0]], v[tile[1]]), to = Math.max(v[tile[0]], v[tile[1]]) + 1;
            int start = Math.min(v[other[0]], v[other[1]]), end = Math.max(v[other[0]], v[other[1]]) + 1;
            int move = d % 2 == 0 ? end - from : start - to;
            if (from + move < 0 || to + move > (across ? w : h) || Math.abs(move) >= shortest) continue;
            shortest = Math.abs(move);
            best = across ? new int[]{move, 0} : new int[]{0, move};
        }
        return best;
    }

    /** The cell at a column and row, or -1. */
    int cellAt(int column, int row) {
        for (int i = 0; i < n; i++) if (x[i] == column && y[i] == row) return i;
        return -1;
    }

    /** One string per row, '#' where there is a cell. */
    Shape(String... rows) {
        h = rows.length;
        int width = 0;
        List<int[]> cells = new ArrayList<>();
        for (int r = 0; r < h; r++) {
            width = Math.max(width, rows[r].length());
            for (int c = 0; c < rows[r].length(); c++)
                if (rows[r].charAt(c) == '#') cells.add(new int[]{c, r});
        }
        w = width;
        n = cells.size();
        x = new int[n];
        y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = cells.get(i)[0];
            y[i] = cells.get(i)[1];
        }
        List<int[]> pairs = new ArrayList<>();
        for (int a = 0; a < n; a++)
            for (int b = 0; b < n; b++)
                if (Math.abs(x[a] - x[b]) + Math.abs(y[a] - y[b]) == 1) pairs.add(new int[]{a, b});
        places = pairs.toArray(new int[0][]);
    }
}
