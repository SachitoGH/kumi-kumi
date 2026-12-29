package com.sachito.kumikumi;

import java.util.*;

/** Run by ./test.sh. Plain Java, no phone needed. */
public final class EngineTest {
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    static String text(Puzzle p) {
        StringBuilder s = new StringBuilder();
        for (int c : p.target) s.append(" CMVYGO".charAt(c));
        return s.toString();
    }

    /** Checks the rules from scratch, without trusting the engine. */
    static void legal(Puzzle p) {
        int[] layers = new int[p.shape.n], mix = new int[p.shape.n];
        check(p.solution.length == 6, "six tiles");
        for (int t = 0; t < 6; t++) {
            int a = p.solution[t][0], b = p.solution[t][1];
            check(Math.abs(p.shape.x[a] - p.shape.x[b]) + Math.abs(p.shape.y[a] - p.shape.y[b]) == 1, "tile on neighbours");
            layers[a]++; layers[b]++;
            mix[a] |= Puzzle.TILES[t][0]; mix[b] |= Puzzle.TILES[t][1];
        }
        for (int i = 0; i < p.shape.n; i++) check(layers[i] == 1 || layers[i] == 2, "one or two layers");
        check(Arrays.equals(mix, p.target), "solution makes the target");
        check(p.solutions >= 1, "solvable");
    }

    /** Arguments: the part to run, so that ./test.sh can run them side by side. */
    public static void main(String[] args) {
        Deck deck;
        try (java.io.InputStream in = new java.io.FileInputStream("res/raw/hard.txt")) {
            deck = new Deck(in);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        Generator g = new Generator(new Random(7), deck);
        switch (args[0]) {
            case "cards" -> cards(g);
            case "levels" -> levels(g, args);
            case "random" -> random(new Generator(new Random(70 + Integer.parseInt(args[1])), deck));
            case "deck" -> deck(deck, Integer.parseInt(args[1]));
            case "runs" -> runs();
            case "board" -> board();
            case "codes" -> codes(g);
            case "paint" -> paint(g, args);
            default -> throw new IllegalArgumentException(args[0]);
        }
        System.out.println(String.join(" ", args) + ": all good");
    }

    static void cards(Generator g) {
        // Every pattern of the 3x3, with its number of solutions, counted without Puzzle's search.
        Map<String, Integer> all = new HashMap<>();
        every(Shape.SQUARE, new int[9], new int[9], 0, all);
        check(all.size() == 138636, "3x3 patterns: " + all.size());
        for (int i = 0; i < 20000; i++) {
            Puzzle p = g.any(Shape.SQUARE);
            legal(p);
            check(all.get(text(p)) == p.solutions, "solution count of " + text(p));
            if (i < 3000) ways(p);
        }

        // Real cards, read from photos. Their printed number is their place from easy to hard.
        String[] real = {"1 YMMYYCCMC", "30 YCCOMOCCY", "35 COCCVYMOY", "36 CGCMOMMGY", "44 MGCOYMYCV"};
        double[] effort = new double[real.length];
        for (int i = 0; i < real.length; i++) {
            String[] r = real[i].split(" ");
            check(all.containsKey(r[1]), "real card can be made");
            Puzzle p = find(g, r[1]);
            Effort e = new Effort(p.shape, p.target);
            effort[i] = e.score();
            System.out.printf("real card %s: %d mixes, %d ways, effort %.1f (%.0f, %.1f)%n", r[0], p.mixes, p.solutions, effort[i], e.beginner, e.reader);
        }
        // 35 and 36 are neighbours, and come out swapped.
        check(effort[0] < effort[1] && effort[1] < Math.min(effort[2], effort[3]) && Math.max(effort[2], effort[3]) < effort[4], "real cards in their printed order");
        // Three crosses that the owner solved in 25 seconds or so, though they have a single solution: most of it is forced.
        for (String easy : new String[]{"MCMVGGOY", "OOCCVCYO", "YOVVVCYY"}) {
            Effort e = new Effort(Shape.ALL[2], colours(easy));
            check(e.forced >= 3 && e.score() < .9 * Generator.LISTED[2][1], "an easy cross is not taken for a hard one");
        }
        efforts(g);
        try {
            g.any(new Shape("####", "####", "####", "#..."));
            check(false, "13 cells must be refused");
        } catch (IllegalArgumentException expected) { }

        Puzzle p = g.any(Shape.SQUARE);
        check(text(Puzzle.load(Shape.SQUARE, p.save())).equals(text(p)), "save and load");
        for (String bad : new String[]{"", "x", "0,8 1,2 3,4 5,6 7,8 0,1", "0,1 0,1 0,1 0,1 0,1 0,1"})
            check(Puzzle.load(Shape.SQUARE, bad) == null, "refuses " + bad);
    }

    /** All the solutions are there once, the card's own first, and any two tiles that overlap can be taken apart inside the grid. */
    static void ways(Puzzle p) {
        java.util.List<int[][]> ways = p.ways();
        check(ways.size() == p.solutions && ways.get(0) == p.solution, "every solution of " + text(p));
        Set<String> seen = new HashSet<>();
        for (int[][] way : ways) {
            check(java.util.Arrays.equals(Puzzle.colours(p.shape, way), p.target), "a solution makes the card");
            StringBuilder s = new StringBuilder();
            for (int t = 0; t < 6; t++) {
                int[] a = way[t];
                s.append(t < 3 ? Math.min(a[0], a[1]) + "," + Math.max(a[0], a[1]) : a[0] + "," + a[1]).append(' ');
                for (int u = 0; u < t; u++) {
                    int[] b = way[u];
                    if (a[0] != b[0] && a[0] != b[1] && a[1] != b[0] && a[1] != b[1]) continue;
                    check(p.shape.slideOff(a, b) != null || p.shape.slideOff(b, a) != null, "tiles come apart");
                }
            }
            check(seen.add(s.toString()), "no solution twice");
        }
    }

    /** Cards made by hand: whatever is done to the tiles, the card is legal, can be saved, and comes apart. */
    static void board() {
        java.util.Random r = new java.util.Random(9);
        double worst = 0;
        int most = 0, turned = 0;
        for (int i = 0; i < 4000; i++) {
            Board b = new Board();
            if (i == 0) for (int t = 0; t < 6; t++) b.lay(t);
            else while (!b.full()) {
                int t = r.nextInt(6);
                // Every other card is crowded in a corner, for the smallest shapes.
                float wide = i % 2 == 0 ? 4 : 2.2f, high = i % 2 == 0 ? 4 : 3;
                int[] at = b.near(t, wide * r.nextFloat(), high * r.nextFloat(), r.nextInt(4));
                if (at != null) b.at[t] = at;
                else b.lay(t);
                if (b.turn(t, b.at[t][r.nextInt(2)])) turned++;
            }
            long t0 = System.nanoTime();
            Puzzle p = b.card();
            ways(p);
            worst = Math.max(worst, (System.nanoTime() - t0) / 1e6);
            most = Math.max(most, p.solutions);
            check(i > 0 || p.shape.n == 12, "tiles laid by a touch do not overlap");
            check(p.shape.n >= 6 && p.shape.n <= 12, "size of a card made by hand");
            check(p.shape.rows().matches("[#./]{6,30}"), "its shape can be saved");
            check(Puzzle.load(new Shape(p.shape.rows().split("/")), p.save()).same(p), "and the card");
        }
        System.out.printf("cards by hand: up to %d solutions, slowest %.0f ms, %d turns%n", most, worst, turned);
    }

    /** Painting: the cards of every shape in 4x4 that has as many cells as this part looks at. */
    static void paint(Generator g, String[] args) {
        int part = Integer.parseInt(args[1]), shapes = 0, most = 0;
        double worst = 0;
        String slow = "";
        Set<String> done = new HashSet<>();
        if (part == 0) {
            check(new Patterns(Shape.ALL[0]).size() == 138636 && new Patterns(Shape.ALL[1]).size() == 83448
                && new Patterns(Shape.ALL[2]).size() == 33918, "as many cards as counted before");
            Patterns all = new Patterns(Shape.SQUARE);
            java.util.Random r = new java.util.Random(3);
            for (int i = 0; i < 300; i++) { // painting a card cell by cell, never into a dead end
                int[] painted = new int[9];
                int before = all.size();
                for (int c = 0; c < 9; c++) {
                    Patterns.Left left = all.left(painted, 1);
                    int colour;
                    do colour = 1 + r.nextInt(6); while ((left.can[c] >> colour & 1) == 0);
                    painted[c] = colour;
                    int now = all.left(painted, 1).count;
                    check(now > 0 && now <= before, "still possible");
                    before = now;
                }
                Puzzle p = Puzzle.of(Shape.SQUARE, painted);
                check(before == 1 && p != null, "a painted card can be made");
                ways(p);
                painted[4] = painted[4] % 6 + 1;
                check(Puzzle.of(Shape.SQUARE, painted) == null == (all.left(painted, 1).count == 0), "both agree on what is impossible");
            }
        }
        for (int m = 1; m < 1 << 16; m++) {
            int n = Integer.bitCount(m);
            if (n < 6 || n > 12 || (m & 15) == 0 || (m & 0x1111) == 0 || m % 3 != part) continue;
            if (m % 5 != 0) continue; // one shape in five is plenty
            String[] rows = new String[4];
            for (int y = 0; y < 4; y++) {
                StringBuilder s = new StringBuilder();
                for (int x = 0; x < 4; x++) s.append((m >> 4 * y + x & 1) != 0 ? '#' : '.');
                rows[y] = s.toString();
            }
            Shape s = new Shape(rows);
            if (!done.add(s.rows())) continue;
            long t0 = System.nanoTime();
            Patterns p = new Patterns(s);
            double ms = (System.nanoTime() - t0) / 1e6;
            if (ms > worst && shapes > 50) { worst = ms; slow = s.rows(); }
            shapes++;
            most = Math.max(most, p.size());
        }
        System.out.printf("%d shapes, up to %d cards, slowest %.0f ms (%s)%n", shapes, most, worst, slow);
    }

    /** The beginner's mean against the same player really playing, and the best a card can be. */
    static void efforts(Generator g) {
        Random r = new Random(5);
        for (int i = 0; i < 12; i++) {
            Puzzle p = g.any(i % 2 == 0 ? Shape.SQUARE : g.newShape());
            Effort e = new Effort(p.shape, p.target);
            check(e.beginner >= 6 && e.reader >= 6, "six tiles at least");
            int[] laid = {0};
            int games = 20000;
            for (int k = 0; k < games; k++) check(play(p, new int[p.shape.n], new int[p.shape.n], 63, r, laid), "the beginner always gets there");
            double mean = (double) laid[0] / games;
            check(Math.abs(mean / e.beginner - 1) < .05, "beginner: " + e.beginner + " worked out, " + mean + " played");
        }
    }

    static boolean play(Puzzle p, int[] layers, int[] mix, int tiles, Random r, int[] laid) {
        if (tiles == 0) return Arrays.equals(mix, p.target);
        int t;
        do t = r.nextInt(6); while ((tiles >> t & 1) == 0);
        List<int[]> places = new ArrayList<>(Arrays.asList(p.shape.places));
        Collections.shuffle(places, r);
        int a = Puzzle.TILES[t][0], b = Puzzle.TILES[t][1];
        for (int[] q : places) {
            if (a == b && q[0] > q[1] || !room(p, layers, mix, q[0], a) || !room(p, layers, mix, q[1], b)) continue;
            int m0 = mix[q[0]], m1 = mix[q[1]];
            layers[q[0]]++; layers[q[1]]++; mix[q[0]] |= a; mix[q[1]] |= b;
            laid[0]++;
            boolean done = play(p, layers, mix, tiles & ~(1 << t), r, laid);
            layers[q[0]]--; layers[q[1]]--; mix[q[0]] = m0; mix[q[1]] = m1;
            if (done) return true;
        }
        return false;
    }

    /** One more layer of this colour leaves the square able to become what it must be. */
    static boolean room(Puzzle p, int[] layers, int[] mix, int cell, int colour) {
        if (layers[cell] == 2 || (p.target[cell] & colour) == 0) return false;
        return layers[cell] == 0 ? Integer.bitCount(p.target[cell] & ~colour) <= 1 : (mix[cell] | colour) == p.target[cell];
    }

    static void levels(Generator g, String[] args) {
        int n = Integer.parseInt(args[1]);
        Shape s = Shape.ALL[n];
        StringBuilder line = new StringBuilder();
        double worst = 0, before = 0;
        for (int level = 0; level < Generator.LEVELS; level++) {
            Set<String> seen = new HashSet<>();
            double effort = 0;
            int mixes = level < Generator.DECK ? Generator.mixesFor(level, 12 - s.n) : -1;
            for (int i = 0; i < 200; i++) {
                long t0 = System.nanoTime();
                Puzzle p = g.next(n, level);
                if (i > 50) worst = Math.max(worst, (System.nanoTime() - t0) / 1e6);
                legal(p);
                ways(p);
                check(p.shape.rows().equals(s.rows()), "the shape asked for");
                check(mixes < 0 ? p.mixes >= 2 : p.mixes == mixes, "mixes of the level");
                seen.add(text(p));
                effort += Math.log(Effort.of(p)) / 200;
            }
            line.append(String.format("  [%d mixes, effort %.1f, %d new]", mixes, Math.exp(effort), seen.size()));
            check(level == 0 || effort > before + .1, "each level harder than the one before: " + line);
            check(seen.size() > 50, "varied cards: " + line);
            before = effort;
        }
        System.out.printf("%2d cells, slowest %.0f ms:%s%n", s.n, worst, line);
    }

    /** Any shape: always a legal card with the mixes of its level, compact shapes, seldom seen twice. */
    static void random(Generator g) {
        int cards = 1000;
        double[] effort = new double[Generator.LEVELS];
        Set<String> seen = new HashSet<>();
        double worst = 0;
        for (int i = 0; i < cards; i++) {
            int level = i % Generator.LEVELS;
            long t0 = System.nanoTime();
            Puzzle p = g.anyShape(level);
            if (i > 50) worst = Math.max(worst, (System.nanoTime() - t0) / 1e6);
            effort[level] += Math.log(Effort.of(p)) * Generator.LEVELS / cards;
            legal(p);
            ways(p);
            check(p.shape.w <= 4 && p.shape.h <= 4 && p.shape.n >= 8 && p.shape.n <= 10 && p.shape.ends() <= 2, "size of a random shape");
            check(level < Generator.DECK ? p.mixes == Generator.mixesFor(level, 12 - p.shape.n) : p.mixes >= 2, "mixes of the level");
            check(new Shape(p.shape.rows().split("/")).rows().equals(p.shape.rows()), "a shape can be saved");
            check(text(Puzzle.load(new Shape(p.shape.rows().split("/")), p.save())).equals(text(p)), "and its card too");
            seen.add(p.shape.rows());
        }
        for (int i = 0; i < effort.length; i++) {
            System.out.printf("level %d: effort %.1f%n", i + 1, Math.exp(effort[i]));
            check(i == 0 || effort[i] > effort[i - 1] + .15, "each level harder with new shapes");
        }
        System.out.printf("%d shapes in %d random cards, slowest %.0f ms%n", seen.size(), cards, worst);
        check(seen.size() > 300, "varied shapes");
    }

    /** Every look of the hard cards: can be made, and is as hard as it should be. */
    static void deck(Deck deck, int part) {
        int level = Generator.DECK + part;
        String[] lists = {Deck.ANY, Shape.ALL[0].rows(), Shape.ALL[1].rows(), Shape.ALL[2].rows()};
        double[][] ranges = {Generator.ANY, Generator.LISTED[0], Generator.LISTED[1], Generator.LISTED[2]};
        Random r = new Random(6);
        for (int l = 0; l < lists.length; l++) {
            check(deck.size(lists[l], level) >= 15, "enough cards in " + lists[l]);
            double low = 99, high = 0;
            for (int i = 0; i < 1500; i++) {
                Puzzle p = deck.draw(lists[l], level, r);
                legal(p);
                if (i < 100) {
                    Deck.Look look = new Deck.Look(p.shape, p.target, r.nextInt(Deck.LOOKS));
                    check(Math.abs(new Effort(look.shape, look.target).score() / Effort.of(p) - 1) < 1e-6, "as hard once turned");
                }
                check(p.solutions <= (level < Generator.LEVELS - 1 ? 6 : l == 0 ? 2 : 4), "few solutions");
                check(Effort.forced(p.shape, p.target) <= (level == Generator.LEVELS - 1 ? 0 : 1), "nothing forced on the bare card");
                double e = Effort.of(p);
                low = Math.min(low, e);
                high = Math.max(high, e);
            }
            System.out.printf("%s level %d: effort %.1f to %.1f%n", lists[l], level + 1, low, high);
            check(low > .75 * Generator.goal(level, ranges[l]), "no easy card among the hard ones");
        }
    }

    /** Every number gives its card back, and never changes: people have shared them. */
    static void codes(Generator g) {
        long longest = 0;
        for (int i = 0; i < 1500; i++) {
            Puzzle p = i % 2 == 0 ? g.any(Shape.ALL[i / 2 % 3]) : g.any(g.newShape());
            long code = Code.of(p);
            check(Code.card(code).same(p), "card of its number");
            check(i % 2 == 1 || Code.text(code).length() <= 10, "8 digits for the square, the ring and the cross");
            longest = Math.max(longest, code);
        }
        String[] fixed = {"###/###/### YVMYYOVCC", "###/#.#/### GGOMOMCC", ".##./####/.##. OOCCVCYO", "####/####/##.. CCMMCYYOMG", "####/####/#### CMMYYCCYYCMM"};
        long[] codes = {5673744, 11425356, 13390727, 133894466614L, 2186192575807L};
        for (int i = 0; i < fixed.length; i++) {
            String[] f = fixed[i].split(" ");
            Puzzle p = Puzzle.of(new Shape(f[0].split("/")), colours(f[1]));
            check(p != null, "can be made: " + fixed[i]);
            System.out.println(fixed[i] + " = " + Code.of(p));
            check(codes[i] == Code.of(p), "a number never changes: " + fixed[i]);
        }
        for (long bad : new long[]{-1, 0, Long.MAX_VALUE, 999_999_999_999_999L}) check(Code.card(bad) == null, "no card " + bad);
        System.out.println("longest number: " + Code.text(longest));
    }

    static int[] colours(String text) {
        int[] out = new int[text.length()];
        for (int i = 0; i < out.length; i++) out[i] = Deck.LETTERS.indexOf(text.charAt(i));
        return out;
    }

    static void runs() {
        Run sprint = new Run(false);
        long now = 1000;
        for (int i = 0; i < 5; i++) {
            check(!sprint.over(now) && sprint.level() == i, "sprint goes through the levels");
            sprint.go(now);
            now += 2000;
            sprint.pause(now);
            sprint.card();
            now += 7000; // time between two cards does not count
        }
        sprint.hint();
        check(sprint.over(now) && sprint.used(now) == 20_000, "sprint time");
        Run survival = new Run(true);
        survival.go(0);
        check(survival.left(59_000) == 1000 && !survival.over(59_999) && survival.over(60_000), "survival ends");
        survival.card();
        check(survival.left(60_000) == 30_000, "survival gives time back");
    }

    static Puzzle find(Generator g, String text) {
        while (true) {
            Puzzle p = g.any(Shape.SQUARE);
            if (text(p).equals(text)) return p;
        }
    }

    static void every(Shape s, int[] layers, int[] mix, int t, Map<String, Integer> out) {
        if (t == 6) {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < s.n; i++) {
                if (layers[i] == 0) return;
                b.append(" CMVYGO".charAt(mix[i]));
            }
            out.merge(b.toString(), 1, Integer::sum);
            return;
        }
        int a = Puzzle.TILES[t][0], b = Puzzle.TILES[t][1];
        for (int[] p : s.places) {
            if (a == b && p[0] > p[1] || layers[p[0]] == 2 || layers[p[1]] == 2) continue;
            int m0 = mix[p[0]], m1 = mix[p[1]];
            layers[p[0]]++; layers[p[1]]++; mix[p[0]] |= a; mix[p[1]] |= b;
            every(s, layers, mix, t + 1, out);
            layers[p[0]]--; layers[p[1]]--; mix[p[0]] = m0; mix[p[1]] = m1;
        }
    }
}
