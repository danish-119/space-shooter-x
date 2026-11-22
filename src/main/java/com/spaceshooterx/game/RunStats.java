package com.spaceshooterx.game;

/** Everything measured during one mission; drives stars, rewards, achievements and the results screen. */
public final class RunStats {
    public int kills, spawned, escaped;
    public int shots, hits;
    public int credits;
    public long score;
    public int bestChain, bestMultiplier = 1;
    public double hullDamage;
    public int bombsUsed, abilities, asteroids, pickups;
    public double time;
    public double bossTime;
    public boolean bossKilled;
    public int wave;

    public double accuracy() { return shots == 0 ? 0 : Math.min(1, hits / (double) shots); }

    public double killPercent() { return spawned == 0 ? 1 : kills / (double) spawned; }
}
