package com.spaceshooterx.core;

import java.awt.Color;

/**
 * Game difficulty. Chosen in settings or the mission briefing and applied to every enemy, projectile and
 * reward. Harder settings pay more.
 */
public enum Difficulty {
    CADET("Cadet", "Relaxed. Enemies are fragile and forgiving.", 0.75, 0.6, 0.75, 0.8, new Color(0x4DFF9A)),
    PILOT("Pilot", "The intended experience.", 1.0, 1.0, 1.0, 1.0, new Color(0x3EF2FF)),
    VETERAN("Veteran", "Tougher hulls, denser fire. +30% rewards.", 1.3, 1.35, 1.2, 1.3, new Color(0xFFC247)),
    ACE("Ace", "Brutal. For pilots who have seen it all. +60% rewards.", 1.6, 1.7, 1.4, 1.6, new Color(0xFF4D5E));

    private final String label;
    private final String description;
    public final double enemyHealth;
    public final double enemyDamage;
    public final double enemyFireRate;
    public final double rewards;
    private final Color color;

    Difficulty(String label, String description, double enemyHealth, double enemyDamage, double enemyFireRate,
               double rewards, Color color) {
        this.label = label;
        this.description = description;
        this.enemyHealth = enemyHealth;
        this.enemyDamage = enemyDamage;
        this.enemyFireRate = enemyFireRate;
        this.rewards = rewards;
        this.color = color;
    }

    public String getLabel() { return label; }
    public String getDescription() { return description; }
    public Color getColor() { return color; }

    public Difficulty next() { return values()[(ordinal() + 1) % values().length]; }
    public Difficulty previous() { return values()[(ordinal() + values().length - 1) % values().length]; }

    public static Difficulty byId(String id) {
        for (Difficulty d : values()) if (d.name().equalsIgnoreCase(id)) return d;
        return PILOT;
    }
}
