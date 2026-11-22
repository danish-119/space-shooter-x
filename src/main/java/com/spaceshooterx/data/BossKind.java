package com.spaceshooterx.data;

/** Sector bosses. */
public enum BossKind {
    IRONCLAD("Ironclad", "Dreadnought of the Kepler Belt", "ironclad", 250, 9000, 110, 10000, 1500),
    HIVE_QUEEN("Hive Queen", "Brood Mother of the Crimson Nebula", "hive_queen", 250, 12000, 100, 14000, 2000),
    STORMCALLER("Stormcaller", "Battlecruiser of the Ion Expanse", "stormcaller", 260, 15000, 105, 18000, 2600),
    SINGULARITY("Singularity", "Gravity Dreadnought of the Event Horizon", "singularity", 260, 18000, 100, 22000, 3200),
    OMEGA("Omega Core", "Mind of the Xyrr Swarm", "omega_core", 270, 22000, 100, 30000, 4500);

    public final String title;
    public final String subtitle;
    public final String svg;
    public final int size;
    public final double hp;
    public final double radius;
    public final int score;
    public final int credits;

    BossKind(String title, String subtitle, String svg, int size, double hp, double radius, int score, int credits) {
        this.title = title;
        this.subtitle = subtitle;
        this.svg = svg;
        this.size = size;
        this.hp = hp;
        this.radius = radius;
        this.score = score;
        this.credits = credits;
    }
}
