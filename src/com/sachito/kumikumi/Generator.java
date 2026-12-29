package com.sachito.kumikumi;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Random;

/**
 * Makes theme cards by laying the six real tiles at random, so every card can be made. The hard ones come from the Deck.
 * Difficulty is the Effort of a card. Each level multiplies it by as much as the one before, up to the hardest cards of
 * the shape. As in the real deck, the first card has no mixed colour, and more come with the levels.
 */
final class Generator {
    static final int LEVELS = 5;
    /** From this level on the cards come from the deck. */
    static final int DECK = 3;
    /** The effort of the easiest and of the hardest level: for new shapes, and for each shape of the list. */
    static final double[] ANY = {11, 48}, LISTED[] = {{15, 50}, {9, 30}, {9, 30}};
    private static final int MOST_ENDS = 2, BATCH = 24, AMONG = 5, TRIES = 3000, SHAPES = 8, CARDS_A_SHAPE = 3;

    /** The effort a level asks for. */
    static double goal(int level, double[] range) {
        return range[0] * Math.pow(range[1] / range[0], level / (LEVELS - 1.));
    }

    /** The level a card is worth, whatever its shape: the nearest one. */
    static int levelOf(Puzzle p) {
        double effort = Effort.of(p);
        int level = 0;
        while (level < LEVELS - 1 && effort >= Math.sqrt(goal(level, ANY) * goal(level + 1, ANY))) level++;
        return level;
    }

    private final Random random;
    private final Deck deck;

    Generator(Random random, Deck deck) {
        this.random = random;
        this.deck = deck;
    }

    /** How many mixed colours a level has, below those of the deck. doubled is the number of cells that get two layers: no card can have more. */
    static int mixesFor(int level, int doubled) {
        return Math.round(level * doubled / (LEVELS - 2f));
    }

    /** A card of a new, compact shape. */
    Puzzle anyShape(int level) {
        if (level >= DECK) return deck.draw(Deck.ANY, level, random);
        double goal = goal(level, ANY), nearest = 0;
        Puzzle best = null;
        for (int i = 0; i < SHAPES || best == null; i++)
            for (Puzzle p : cards(newShape(), level, CARDS_A_SHAPE, 0)) {
                double off = off(p, goal);
                if (best != null && off >= nearest) continue;
                best = p;
                nearest = off;
            }
        return best;
    }

    private static double off(Puzzle p, double goal) {
        return Math.abs(Math.log(Effort.of(p) / goal));
    }

    Shape newShape() {
        while (true) {
            Shape shape = Shape.random(random);
            if (shape.ends() <= MOST_ENDS && cover(shape, new int[Puzzle.TILES.length][], new int[shape.n], 0, shape.n)) return shape;
        }
    }

    /** A card of a shape of the list, by its place there. */
    Puzzle next(int listed, int level) {
        Shape shape = Shape.ALL[listed];
        if (level >= DECK) return deck.draw(shape.rows(), level, random);
        double goal = goal(level, LISTED[listed]);
        Puzzle[] batch = cards(shape, level, BATCH, AMONG);
        double[] off = new double[batch.length];
        Integer[] order = new Integer[batch.length];
        for (int i = 0; i < batch.length; i++) {
            off[i] = off(batch[i], goal);
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingDouble(i -> off[i]));
        return batch[order[random.nextInt(AMONG)]];
    }

    /** Cards with the mixes of the level. Fewer than wanted, but no less than least, on a shape that hardly has any. */
    private Puzzle[] cards(Shape shape, int level, int wanted, int least) {
        int mixes = mixesFor(level, 2 * Puzzle.TILES.length - shape.n), size = 0;
        Puzzle[] out = new Puzzle[wanted];
        for (int tries = 0; size < wanted && (size < least || tries < TRIES); tries++) {
            int[][] places = lay(shape);
            if (Puzzle.mixes(Puzzle.colours(shape, places)) == mixes) out[size++] = new Puzzle(shape, places);
        }
        return Arrays.copyOf(out, size);
    }

    Puzzle any(Shape shape) {
        return new Puzzle(shape, lay(shape));
    }

    private int[][] lay(Shape shape) {
        int tiles = Puzzle.TILES.length;
        int[][] places = new int[tiles][];
        if (!cover(shape, places, new int[shape.n], 0, shape.n))
            throw new IllegalArgumentException("The six tiles cannot cover this shape");
        // Which tile goes where makes no difference to the cover: hand them out at random.
        for (int i = tiles - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int[] p = places[i];
            places[i] = places[j];
            places[j] = p;
        }
        return places;
    }

    /** Finds six places that cover the shape, starting each time with the bare cell that has the fewest ways left. */
    private boolean cover(Shape shape, int[][] out, int[] layers, int t, int bare) {
        if (t == out.length) return bare == 0;
        if (bare > 2 * (out.length - t)) return false;
        int cell = -1, fewest = Integer.MAX_VALUE;
        if (bare > 0) {
            int[] ways = new int[shape.n];
            for (int[] p : shape.places) if (free(p, layers)) ways[p[0]]++;
            for (int k = 0, i = random.nextInt(shape.n); k < shape.n; k++, i = (i + 1) % shape.n)
                if (layers[i] == 0 && ways[i] < fewest) {
                    fewest = ways[i];
                    cell = i;
                }
            if (fewest == 0) return false;
        }
        int len = shape.places.length, from = random.nextInt(len), step = stepFor(len);
        for (int k = 0; k < len; k++) {
            int[] p = shape.places[(from + k * step) % len];
            if (cell >= 0 && p[0] != cell && p[1] != cell || !free(p, layers)) continue;
            int left = bare - (layers[p[0]] == 0 ? 1 : 0) - (layers[p[1]] == 0 ? 1 : 0);
            layers[p[0]]++;
            layers[p[1]]++;
            out[t] = p;
            if (cover(shape, out, layers, t + 1, left)) return true;
            layers[p[0]]--;
            layers[p[1]]--;
        }
        return false;
    }

    private static boolean free(int[] p, int[] layers) {
        return layers[p[0]] < Puzzle.MAX_LAYERS && layers[p[1]] < Puzzle.MAX_LAYERS;
    }

    /** A random stride that still visits every place once. */
    private int stepFor(int len) {
        while (true) {
            int s = 1 + random.nextInt(len), a = s, b = len;
            while (b != 0) { int r = a % b; a = b; b = r; }
            if (a == 1) return s;
        }
    }
}
