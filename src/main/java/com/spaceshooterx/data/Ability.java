package com.spaceshooterx.data;

/** Ship special abilities (one per hull), triggered with the ability key. */
public enum Ability {
    OVERDRIVE("Overdrive", "ab_overdrive", 20, 5.0,
        "Doubles fire rate and weapon damage +25% for 5 seconds."),
    PHASE_DASH("Phase Dash", "ab_dash", 4, 0.35,
        "Blink a short distance in your move direction, invulnerable while phasing."),
    AEGIS("Aegis", "ab_aegis", 22, 3.0,
        "Instantly restores your shield and makes you invulnerable for 3 seconds."),
    CHRONO("Chrono Field", "ab_chrono", 24, 4.0,
        "Slows every enemy and enemy projectile to 35% speed for 4 seconds."),
    EMP("EMP Pulse", "ab_emp", 18, 2.0,
        "Erases all enemy projectiles and stuns enemies for 2 seconds."),
    NOVA_BURST("Nova Burst", "ab_nova", 16, 0.6,
        "Unleashes a stellar shockwave that deals massive damage around your ship.");

    public final String title;
    public final String icon;
    public final double cooldown;
    public final double duration;
    public final String description;

    Ability(String title, String icon, double cooldown, double duration, String description) {
        this.title = title;
        this.icon = icon;
        this.cooldown = cooldown;
        this.duration = duration;
        this.description = description;
    }
}
