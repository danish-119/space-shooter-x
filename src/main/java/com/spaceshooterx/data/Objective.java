package com.spaceshooterx.data;

/** The third-star challenge of a stage. */
public enum Objective {
    KILL_PERCENT("Destroy %d%% of all hostiles"),
    NO_HULL_DAMAGE("Take no hull damage"),
    COMBO_CHAIN("Build a %d-kill combo chain"),
    COLLECT_CREDITS("Collect %d credits"),
    ASTEROIDS("Destroy %d asteroids"),
    NO_BOMBS("Clear without using a Nova bomb"),
    BOSS_TIME("Defeat the boss within %d seconds"),
    HULL_ABOVE("Finish with at least %d%% hull");

    private final String format;

    Objective(String format) { this.format = format; }

    public String describe(int value) { return format.contains("%d") ? String.format(format, value) : format; }
}
