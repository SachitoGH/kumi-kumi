package com.sachito.kumikumi;

/** ./tools/card.sh <number>: what the card with this number is, and how hard. */
final class Card {
    public static void main(String[] args) {
        for (String a : args) {
            Puzzle p = Code.card(Long.parseLong(a.replaceAll("\\D", "")));
            if (p == null) {
                System.out.println(a + ": no such card");
                continue;
            }
            Effort e = new Effort(p.shape, p.target);
            System.out.printf("%s: level %d, effort %.1f (beginner %.0f, reader %.1f), %d forced at the start, %d solutions%n",
                Code.text(Code.of(p)), Generator.levelOf(p) + 1, e.score(), e.beginner, e.reader, e.forced, p.solutions);
            for (int y = 0; y < p.shape.h; y++) {
                StringBuilder s = new StringBuilder("  ");
                for (int x = 0; x < p.shape.w; x++) s.append(p.shape.cellAt(x, y) < 0 ? '.' : Deck.LETTERS.charAt(p.target[p.shape.cellAt(x, y)])).append(' ');
                System.out.println(s);
            }
        }
    }
}
