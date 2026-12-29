package com.sachito.kumikumi;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Everything kept between two launches: options, current card, cards kept, scores and records. */
final class Game {
    static final int CARDS_TO_WIN = 3;
    /** Modes; 2 to 4 is that many players. The numbers are saved. */
    static final int FREE = 0, SPRINT = 1, MOST_PLAYERS = 4, SURVIVAL = 5;
    /** Not a shape of the list, but a new one for each card. */
    static final int ANY = -2;

    private final SharedPreferences saved;
    int level, mode, shape;
    /** clock: free play and players race a clock. */
    boolean marks, clock, sound;
    /** The player has found out that a solution, or a hint, can be touched, and the card to pause. */
    boolean touched, lifted, paused;
    private List<Puzzle> cards; // once read
    final int[] won = new int[MOST_PLAYERS];

    Game(Context c) {
        saved = c.getSharedPreferences("game", Context.MODE_PRIVATE);
        mode = within(saved.getInt("mode", FREE), FREE, SURVIVAL);
        if (saved.getInt("version", 0) < 1) shorten();
        if (saved.getInt("version", 0) < 2) fiveLevels();
        level = within(saved.getInt("level", 1), 0, Generator.LEVELS - 1);
        shape = saved.getInt("shape", 0);
        if (shape < 0 || shape >= Shape.ALL.length) shape = ANY;
        marks = saved.getBoolean("marks", false);
        clock = saved.getBoolean("clock", false);
        sound = saved.getBoolean("sound", true);
        touched = saved.getBoolean("touched", false);
        lifted = saved.getBoolean("lifted", false);
        paused = saved.getBoolean("paused", false);
        for (int i = 0; i < won.length; i++) won[i] = within(saved.getInt("won" + i, 0), 0, CARDS_TO_WIN);
    }

    /** Until 4.2 the list had ten shapes, and cards were saved with their place in it. */
    private void shorten() {
        String[] old = {"###/###/###", "###/#.#/###", "##../###./.###/..##", ".##./####/.##.", "#.../##../###./####",
            "..#../.###./#####", "#..#/####/####", "####/####", "####/#..#/####", "####/#..#/#..#"};
        SharedPreferences.Editor e = saved.edit().putInt("version", 1);
        String card = saved.getString("now", "");
        if (card.matches("\\d:.*")) e.putString("now", old[card.charAt(0) - '0'] + card.substring(1));
        int was = saved.getInt("shape", 0);
        e.putInt("shape", was == 3 ? 2 : was == 0 || was == 1 ? was : ANY);
        for (int run : new int[]{SPRINT, SURVIVAL}) {
            e.putLong("record_" + run + "_2", saved.getLong("record_" + run + "_3", 0)).remove("record_" + run + "_-1");
            for (int i = 3; i < old.length; i++) e.remove("record_" + run + "_" + i);
        }
        e.commit();
    }

    /** Until 4.7 there were six levels. The runs were easier, so their records go. */
    private void fiveLevels() {
        int was = saved.getInt("level", 1);
        SharedPreferences.Editor e = saved.edit().putInt("version", 2).putInt("level", was > 2 ? was - 1 : was);
        for (String key : saved.getAll().keySet()) if (key.startsWith("record_")) e.remove(key);
        e.commit();
    }

    private static int within(int v, int low, int high) {
        return Math.max(low, Math.min(high, v));
    }

    void save() {
        SharedPreferences.Editor e = saved.edit()
            .putInt("level", level).putInt("mode", mode).putInt("shape", shape).putBoolean("marks", marks)
            .putBoolean("clock", clock).putBoolean("sound", sound)
            .putBoolean("touched", touched).putBoolean("lifted", lifted).putBoolean("paused", paused);
        for (int i = 0; i < won.length; i++) e.putInt("won" + i, won[i]);
        e.apply();
    }

    boolean versus() {
        return mode >= 2 && mode <= MOST_PLAYERS;
    }

    /** A run of several cards with a score. */
    boolean run() {
        return mode == SPRINT || mode == SURVIVAL;
    }

    boolean timed() {
        return run() || clock;
    }

    /** The player who has three cards, or -1. */
    int winner() {
        for (int i = 0; versus() && i < mode; i++) if (won[i] == CARDS_TO_WIN) return i;
        return -1;
    }

    void newMatch() {
        Arrays.fill(won, 0);
        save();
    }

    // The current card and those kept are saved as "shape:tiles", the shape as its rows.

    private static String write(Puzzle p) {
        return p.shape.rows() + ":" + p.save();
    }

    private static Puzzle read(String s) {
        String[] v = s.split(":");
        return v.length == 2 && v[0].matches("[#./]{6,30}") ? Puzzle.load(new Shape(v[0].split("/")), v[1]) : null;
    }

    void saveCard(Puzzle p) {
        saved.edit().putString("now", write(p)).apply();
    }

    Puzzle loadCard() {
        return read(saved.getString("now", ""));
    }

    /** The cards kept or made by the player, latest first. */
    List<Puzzle> cards() {
        if (cards != null) return cards;
        List<Puzzle> out = new ArrayList<>();
        for (String s : saved.getString("cards", "").split(";")) {
            Puzzle p = read(s);
            if (p != null) out.add(p);
        }
        return cards = out;
    }

    boolean kept(Puzzle p) {
        for (Puzzle k : cards()) if (k.same(p)) return true;
        return false;
    }

    /** Keeps a card, first in the list, or lets it go. */
    void keep(Puzzle p, boolean on) {
        List<Puzzle> now = new ArrayList<>(cards());
        now.removeIf(k -> k.same(p));
        if (on) now.add(0, p);
        cards = now;
        StringBuilder s = new StringBuilder();
        for (Puzzle k : now) s.append(s.length() > 0 ? ";" : "").append(write(k));
        saved.edit().putString("cards", s.toString()).apply();
    }

    // Records: milliseconds for a sprint, cards for survival. 0 means none yet.

    /** Until 4.23 the cards were easier: those records stay on the phone as "record_...", but no longer count. */
    private String record() {
        return "best_" + mode + "_" + shape;
    }

    long best() {
        return saved.getLong(record(), 0);
    }

    /** True if it beats an earlier record. */
    boolean score(long value) {
        long best = best();
        boolean better = value > 0 && (best == 0 || (mode == SPRINT ? value < best : value > best));
        if (better) saved.edit().putLong(record(), value).apply();
        return better && best > 0;
    }
}
