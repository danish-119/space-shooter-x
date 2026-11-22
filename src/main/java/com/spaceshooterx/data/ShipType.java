package com.spaceshooterx.data;

import java.awt.Color;

/** Player hulls. Stats are base values before shop upgrades. */
public enum ShipType {
    VANGUARD("Vanguard", "Balanced interceptor", "vanguard", 100, 50, 330, 1.00, 1.00, Ability.OVERDRIVE, 0, 1,
        "#e6eefc", "#8fa3c7", "#34436a", "#3ef2ff", "#4cc9ff",
        "The fleet's trusted all-rounder. Forgiving hull, steady guns and an Overdrive core for when things get loud."),
    STRIKER("Striker", "High-speed skirmisher", "striker", 75, 40, 420, 1.15, 0.95, Ability.PHASE_DASH, 5000, 3,
        "#ffe0e6", "#d0485e", "#4a1422", "#ffc247", "#ff7a4a",
        "A needle built for speed. Fragile, but nothing in the sector can catch it - especially mid Phase Dash."),
    BULWARK("Bulwark", "Armoured gunboat", "bulwark", 150, 80, 270, 0.90, 1.10, Ability.AEGIS, 9000, 5,
        "#fff1d0", "#c8a050", "#4a3612", "#4dff9a", "#ffb03c",
        "A flying fortress. Slow to turn, slower to die. Aegis turns the worst moment into a free one."),
    PHANTOM("Phantom", "Stealth wing", "phantom", 90, 60, 360, 1.05, 1.05, Ability.CHRONO, 15000, 8,
        "#e4dcff", "#6a5ab0", "#1c1440", "#ff3d8b", "#b06bff",
        "Experimental stealth wing. Its Chrono Field bends time itself, giving you room to thread any bullet storm."),
    TEMPEST("Tempest", "Storm-coil gunship", "tempest", 110, 70, 340, 1.10, 1.00, Ability.EMP, 22000, 11,
        "#dcf6ff", "#4a90c8", "#0e2c4a", "#c8f8ff", "#3ea8ff",
        "Twin-boom gunship wrapped around an arc coil. Its EMP wipes the sky clean of enemy fire."),
    NOVA("Nova", "Star-reactor flagship", "nova", 120, 90, 320, 1.00, 1.25, Ability.NOVA_BURST, 32000, 14,
        "#fff6e0", "#e0b060", "#5a3a10", "#ff7a2a", "#ffd06a",
        "A flagship powered by a captive star. Hits harder than anything else and detonates it on command.");

    public final String title;
    public final String role;
    public final String svg;
    public final int hull;
    public final int shield;
    public final int speed;
    public final double fireRate;
    public final double damage;
    public final Ability ability;
    public final int price;
    public final int levelRequired;
    public final Color hullLight, hullMid, hullDark, accent, glow;
    public final String lore;

    ShipType(String title, String role, String svg, int hull, int shield, int speed, double fireRate, double damage,
             Ability ability, int price, int levelRequired,
             String light, String mid, String dark, String accent, String glow, String lore) {
        this.title = title;
        this.role = role;
        this.svg = svg;
        this.hull = hull;
        this.shield = shield;
        this.speed = speed;
        this.fireRate = fireRate;
        this.damage = damage;
        this.ability = ability;
        this.price = price;
        this.levelRequired = levelRequired;
        this.hullLight = Color.decode(light);
        this.hullMid = Color.decode(mid);
        this.hullDark = Color.decode(dark);
        this.accent = Color.decode(accent);
        this.glow = Color.decode(glow);
        this.lore = lore;
    }

    public static ShipType byId(String id) {
        for (ShipType s : values()) if (s.name().equalsIgnoreCase(id)) return s;
        return VANGUARD;
    }
}
