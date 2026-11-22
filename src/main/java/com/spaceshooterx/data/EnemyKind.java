package com.spaceshooterx.data;

/** Xyrr enemy ship classes. Size is the on-screen sprite size in virtual pixels. */
public enum EnemyKind {
    SCOUT("Scout", "scout", 56, 20, 22, 100, 6, "Light skirmisher. Swoops in formation and snipes with single shots."),
    RAIDER("Raider", "raider", 66, 46, 26, 200, 10, "Strafes across the sky firing aimed three-round bursts."),
    GUNSHIP("Gunship", "gunship", 84, 170, 36, 450, 24, "Armoured attack ship that fills the screen with fans of shells."),
    DART("Dart", "dart", 54, 26, 20, 160, 8, "Locks on, flashes red, then dives straight at you. Keep moving."),
    MINELAYER("Minelayer", "minelayer", 80, 95, 34, 350, 18, "Crosses the field seeding proximity mines. Shoot mines to defuse them."),
    LANCER("Lancer", "lancer", 70, 75, 28, 380, 18, "Charges a long-range beam along a red warning line. Dodge sideways."),
    CARRIER("Carrier", "carrier", 124, 420, 54, 900, 45, "Slow hangar ship that keeps launching scouts until destroyed."),
    WARDEN("Warden", "warden", 74, 130, 30, 500, 22, "Shields nearby allies so they take 70% less damage. Kill it first.");

    public final String title;
    public final String svg;
    public final int size;
    public final double hp;
    public final double radius;
    public final int score;
    public final int credits;
    public final String description;

    EnemyKind(String title, String svg, int size, double hp, double radius, int score, int credits, String description) {
        this.title = title;
        this.svg = svg;
        this.size = size;
        this.hp = hp;
        this.radius = radius;
        this.score = score;
        this.credits = credits;
        this.description = description;
    }
}
