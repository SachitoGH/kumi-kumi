package com.sachito.kumikumi;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Writes res/raw/hard.txt, the cards of the two hardest levels: ./tools/hardcards.sh (under a minute).
 * It goes through every card of every shape the app can show, one for all its looks (turned, mirrored, colours swapped).
 */
final class HardCards {
    /** For each of the two levels: cards for a shape of the list, cards for new shapes, and how many of those one shape may give. */
    private static final int[] LISTED = {30, 15}, ANY = {400, 200}, MOST = {4, 12};
    /** How many cards of a shape are worth the full measure. */
    private static final int PROMISING = 600;
    /** How many pieces may be forced on the bare card, for each of the two levels: that is what makes a card easy to read. */
    private static final int[] FORCED = {1, 0};
    /** And how many solutions it may have: with many, a lucky guess is enough. A single shape has too few cards to ask for 2. */
    private static final int[] SOLUTIONS = {6, 2}, SOLUTIONS_LISTED = {6, 4};
    private static final int LEAST_MIXES = 2, SIDE = 4;

    private record Card(Shape shape, int[] target, int forced, int solutions, double effort) {
        String text() {
            StringBuilder s = new StringBuilder();
            for (int c : target) s.append(Deck.LETTERS.charAt(c));
            return s.toString();
        }
    }

    public static void main(String[] args) throws IOException {
        Map<String, Shape> shapes = new TreeMap<>();
        for (int m = 1; m < 1 << SIDE * SIDE; m++) {
            int n = Integer.bitCount(m);
            if (n < 8 || n > 10 || !whole(m)) continue;
            Shape s = shape(m);
            if (s.ends() <= 2) shapes.putIfAbsent(first(s), s);
        }
        List<List<Card>> found = shapes.values().parallelStream().map(HardCards::cards).filter(l -> !l.isEmpty()).collect(Collectors.toList());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Shape.ALL.length; i++) {
            Shape s = Shape.ALL[i];
            List<Card> all = found.stream().filter(l -> first(l.get(0).shape).equals(first(s))).findFirst().orElseThrow();
            // The shape as the list has it, not another look of it.
            List<Card> here = all.stream().map(c -> as(c, s.rows())).collect(Collectors.toList());
            for (int level = Generator.DECK; level < Generator.LEVELS; level++)
                write(out, s.rows(), level, pick(here, level, Generator.LISTED[i], SOLUTIONS_LISTED, LISTED[level - Generator.DECK], LISTED[level - Generator.DECK]));
        }
        List<Card> all = found.stream().flatMap(List::stream).collect(Collectors.toList());
        for (int level = Generator.DECK; level < Generator.LEVELS; level++)
            write(out, Deck.ANY, level, pick(all, level, Generator.ANY, SOLUTIONS, ANY[level - Generator.DECK], MOST[level - Generator.DECK]));
        Files.writeString(Path.of(args[0]), out);
        System.out.println(found.size() + " shapes");
    }

    /** The hardest for the last level, and those nearest to its goal for the one before. */
    private static List<Card> pick(List<Card> from, int level, double[] range, int[] solutions, int wanted, int most) {
        double goal = Generator.goal(level, range);
        Comparator<Card> order = level == Generator.LEVELS - 1 ? Comparator.comparingDouble(c -> -c.effort)
            : Comparator.comparingDouble(c -> Math.abs(Math.log(c.effort / goal)));
        Map<Shape, Integer> given = new HashMap<>();
        List<Card> out = new ArrayList<>();
        for (Card c : from.stream().sorted(order).collect(Collectors.toList()))
            if (c.forced <= FORCED[level - Generator.DECK] && c.solutions <= solutions[level - Generator.DECK]
                && out.size() < wanted && given.merge(c.shape, 1, Integer::sum) <= most) out.add(c);
        return out;
    }

    private static void write(StringBuilder out, String list, int level, List<Card> cards) {
        double[] e = cards.stream().mapToDouble(c -> c.effort).sorted().toArray();
        Map<String, List<String>> lines = new TreeMap<>();
        for (Card c : cards) lines.computeIfAbsent(c.shape.rows(), k -> new ArrayList<>()).add(c.text());
        lines.forEach((shape, l) -> out.append(list).append(' ').append(level).append(' ').append(shape).append(' ').append(String.join(" ", l)).append('\n'));
        System.out.printf("%s, level %d: %d cards on %d shapes, effort %.1f to %.1f, median %.1f%n", list, level + 1, e.length, lines.size(),
            e[0], e[e.length - 1], e[e.length / 2]);
    }

    /** The promising cards of a shape, measured. */
    private static List<Card> cards(Shape s) {
        Patterns all = new Patterns(s);
        return IntStream.range(0, all.size()).mapToObj(all::card).filter(c -> Puzzle.mixes(c) >= LEAST_MIXES)
            .map(c -> new Card(s, c, Effort.forced(s, c), 0, 0)).filter(c -> c.forced <= FORCED[0] && isFirst(s, c.target))
            .map(c -> new Card(s, c.target, c.forced, Puzzle.of(s, c.target).solutions, Effort.reader(s, c.target)))
            .filter(c -> c.solutions <= SOLUTIONS[0])
            .sorted(Comparator.comparing((Card c) -> c.forced > FORCED[1] || c.solutions > SOLUTIONS_LISTED[1]).thenComparing(c -> -c.effort)).limit(PROMISING)
            .map(c -> new Card(s, c.target, c.forced, c.solutions, new Effort(s, c.target).score())).collect(Collectors.toList());
    }

    private static Card as(Card c, String rows) {
        for (int i = 0; ; i++) {
            Deck.Look look = new Deck.Look(c.shape, c.target, i);
            if (look.shape.rows().equals(rows)) return new Card(Shape.ALL[place(rows)], look.target, c.forced, c.solutions, c.effort);
        }
    }

    private static int place(String rows) {
        for (int i = 0; ; i++) if (Shape.ALL[i].rows().equals(rows)) return i;
    }

    /** One look stands for all those of a card on the same shape. */
    private static boolean isFirst(Shape s, int[] target) {
        String mine = null;
        for (int i = 0; i < Deck.LOOKS; i++) {
            Deck.Look look = new Deck.Look(s, target, i);
            if (!look.shape.rows().equals(s.rows())) continue;
            String text = new Card(s, look.target, 0, 0, 0).text();
            if (mine == null) mine = text; // look 0 is the card itself
            else if (text.compareTo(mine) < 0) return false;
        }
        return true;
    }

    private static String first(Shape s) {
        Set<String> all = new HashSet<>();
        int[] plain = new int[s.n];
        java.util.Arrays.fill(plain, Puzzle.C);
        for (int i = 0; i < 8; i++) all.add(new Deck.Look(s, plain, i).shape.rows());
        return all.stream().min(Comparator.naturalOrder()).get();
    }

    private static boolean whole(int m) {
        for (int s = m & -m; ; ) {
            int t = (s | s << 4 | s >> 4 | (s & 0x7777) << 1 | (s & 0xEEEE) >> 1) & m;
            if (t == s) return s == m;
            s = t;
        }
    }

    private static Shape shape(int m) {
        int left = SIDE, right = 0, top = SIDE, bottom = 0;
        for (int i = 0; i < SIDE * SIDE; i++) if ((m >> i & 1) != 0) {
            left = Math.min(left, i % SIDE);
            right = Math.max(right, i % SIDE);
            top = Math.min(top, i / SIDE);
            bottom = Math.max(bottom, i / SIDE);
        }
        String[] rows = new String[bottom - top + 1];
        for (int y = top; y <= bottom; y++) {
            StringBuilder s = new StringBuilder();
            for (int x = left; x <= right; x++) s.append((m >> SIDE * y + x & 1) != 0 ? '#' : '.');
            rows[y - top] = s.toString();
        }
        return new Shape(rows);
    }
}
