package com.sachito.kumikumi;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The hard cards, found once and for all by tools/HardCards.java among all those that exist: chance would hardly ever make one.
 * Each comes out turned, mirrored and with its colours swapped at random, which makes up to 48 cards of it.
 */
final class Deck {
    static final String ANY = "?", LETTERS = " CMVYGO";
    private static final int TURNS = 8;
    /** Every way to swap blue, pink and yellow. */
    private static final int[][] SWAPS = {{1, 2, 4}, {1, 4, 2}, {2, 1, 4}, {2, 4, 1}, {4, 1, 2}, {4, 2, 1}};
    static final int LOOKS = TURNS * SWAPS.length;

    /** By list, as "shape level" or "? level": the shape and the colours of each card. */
    private final Map<String, List<String[]>> cards = new HashMap<>();

    /** One line for each list and shape: the list, the level, the shape, its cards. */
    Deck(InputStream in) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in))) {
            for (String line; (line = r.readLine()) != null; ) {
                String[] v = line.split(" ");
                List<String[]> list = cards.computeIfAbsent(v[0] + " " + v[1], k -> new ArrayList<>());
                for (int i = 3; i < v.length; i++) list.add(new String[]{v[2], v[i]});
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    int size(String list, int level) {
        List<String[]> all = cards.get(list + " " + level);
        return all == null ? 0 : all.size();
    }

    /** A card of a list: ANY, or the rows of a shape, which is then kept as it is. */
    Puzzle draw(String list, int level, Random random) {
        List<String[]> all = cards.get(list + " " + level);
        String[] card = all.get(random.nextInt(all.size()));
        Shape shape = new Shape(card[0].split("/"));
        int[] target = new int[shape.n];
        for (int i = 0; i < target.length; i++) target[i] = LETTERS.indexOf(card[1].charAt(i));
        while (true) {
            Look look = new Look(shape, target, random.nextInt(LOOKS));
            if (list.equals(ANY) || look.shape.rows().equals(list)) return Puzzle.of(look.shape, look.target);
        }
    }

    /** A card seen another way: turned or mirrored, with its colours swapped. Just as hard. */
    static final class Look {
        final Shape shape;
        final int[] target;

        Look(Shape from, int[] colours, int look) {
            int turn = look % TURNS;
            int[] swap = SWAPS[look / TURNS];
            boolean flip = (turn & 4) != 0;
            int[][] at = new int[flip ? from.w : from.h][flip ? from.h : from.w];
            for (int i = 0; i < from.n; i++) {
                int x = (turn & 1) != 0 ? from.w - 1 - from.x[i] : from.x[i], y = (turn & 2) != 0 ? from.h - 1 - from.y[i] : from.y[i];
                int colour = 0;
                for (int k = 0; k < swap.length; k++) if ((colours[i] >> k & 1) != 0) colour |= swap[k];
                at[flip ? x : y][flip ? y : x] = colour;
            }
            String[] rows = new String[at.length];
            for (int r = 0; r < rows.length; r++) {
                StringBuilder s = new StringBuilder();
                for (int c : at[r]) s.append(c == 0 ? '.' : '#');
                rows[r] = s.toString();
            }
            shape = new Shape(rows);
            target = new int[shape.n];
            for (int i = 0; i < target.length; i++) target[i] = at[shape.y[i]][shape.x[i]];
        }
    }
}
