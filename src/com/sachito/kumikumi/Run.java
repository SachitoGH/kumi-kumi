package com.sachito.kumikumi;

/** A clock that can be paused, and the score of a run of cards. Times in milliseconds. */
final class Run {
    static final int SPRINT_CARDS = Generator.LEVELS;
    static final long HINT_COST = 10_000, SURVIVAL_START = 60_000;

    private final boolean survival;
    private long spent, since = -1, earned;
    int cards;

    Run(boolean survival) {
        this.survival = survival;
    }

    void go(long now) {
        if (since < 0) since = now;
    }

    void pause(long now) {
        if (since >= 0) spent += now - since;
        since = -1;
    }

    /** Time used so far, hints included. */
    long used(long now) {
        return spent + (since < 0 ? 0 : now - since);
    }

    long left(long now) {
        return Math.max(0, SURVIVAL_START + earned - used(now));
    }

    void hint() {
        spent += HINT_COST;
    }

    /** One card done. Survival gives time back, a little less each time, so that every run ends. */
    void card() {
        if (survival) earned += Math.max(10, 30 - 2 * cards) * 1000L;
        cards++;
    }

    /** The sprint goes through every level once; survival gets harder every two cards. */
    int level() {
        return Math.min(Generator.LEVELS - 1, survival ? cards / 2 : cards);
    }

    boolean over(long now) {
        return survival ? left(now) == 0 : cards == SPRINT_CARDS;
    }
}
