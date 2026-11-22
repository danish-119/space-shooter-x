package com.spaceshooterx.data;

import java.awt.Color;

/**
 * Primary weapons. In a run, power cores raise weapon power 1..5 which changes the firing pattern;
 * the shop level (1..5) raises damage and the power you start each run with.
 */
public enum WeaponType {
    PULSE("Pulse Laser", "w_pulse", 0, 1, 0.105, 9, 960, "#3ef2ff",
        "Rapid parallel laser streams. Gains extra streams with power. Reliable at every range."),
    SCATTER("Scatter Cannon", "w_scatter", 3000, 2, 0.17, 7.5, 800, "#ffc247",
        "A widening fan of shells. Shreds swarms and covers the whole screen at high power."),
    PLASMA("Plasma Lance", "w_plasma", 7000, 6, 0.30, 34, 640, "#b06bff",
        "Slow, heavy plasma bolts that pierce through several targets. Devastating against big ships."),
    SEEKER("Seeker Swarm", "w_seeker", 12000, 9, 0.22, 11, 560, "#4dff9a",
        "Homing micro-missiles that hunt the nearest enemy. Lower damage, but they never miss.");

    public static final int MAX_LEVEL = 5;

    public final String title;
    public final String icon;
    public final int price;
    public final int levelRequired;
    public final double interval;
    public final double damage;
    public final double speed;
    public final Color color;
    public final String description;

    WeaponType(String title, String icon, int price, int levelRequired, double interval, double damage, double speed,
               String color, String description) {
        this.title = title;
        this.icon = icon;
        this.price = price;
        this.levelRequired = levelRequired;
        this.interval = interval;
        this.damage = damage;
        this.speed = speed;
        this.color = Color.decode(color);
        this.description = description;
    }

    /** Price to go from {@code level} to {@code level + 1}. */
    public int upgradeCost(int level) {
        int base = switch (this) { case PULSE -> 1200; case SCATTER -> 1500; case PLASMA -> 1800; case SEEKER -> 2000; };
        return (int) (Math.round(base * Math.pow(1.75, level - 1) / 50.0) * 50);
    }

    /** Damage multiplier from the shop level. */
    public static double levelDamage(int level) { return 1.0 + 0.14 * (level - 1); }

    /** Weapon power each run starts at, from the shop level. */
    public static int startPower(int level) { return 1 + (level >= 3 ? 1 : 0) + (level >= 5 ? 1 : 0); }

    public static WeaponType byId(String id) {
        for (WeaponType w : values()) if (w.name().equalsIgnoreCase(id)) return w;
        return PULSE;
    }
}
