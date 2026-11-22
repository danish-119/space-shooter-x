package com.spaceshooterx.data;

/** Permanent ship systems bought in the shop. They apply to every hull. */
public enum Upgrade {
    HULL("Hull Plating", "hull", 5, 400, "+12% maximum hull per level."),
    SHIELD("Shield Matrix", "shield", 5, 450, "+15% shield capacity and +10% recharge speed per level."),
    ENGINE("Thrusters", "speed", 5, 350, "+6% movement speed per level."),
    REACTOR("Reactor", "firerate", 5, 500, "+7% fire rate per level."),
    MISSILE_POD("Missile Pod", "missile", 3, 1200, "Auto-fires homing missiles. More missiles and faster reloads per level."),
    ABILITY_CORE("Ability Core", "ability", 3, 900, "-12% special ability cooldown per level."),
    BOMB_BAY("Bomb Bay", "bomb", 2, 1000, "+1 Nova bomb carried into every mission per level."),
    MAGNET("Tractor Beam", "magnet", 3, 500, "+45% pickup attraction radius per level."),
    SALVAGE("Salvage Rig", "salvage", 3, 1500, "+12% credits from every source per level.");

    public final String title;
    public final String icon;
    public final int maxLevel;
    public final int baseCost;
    public final String description;

    Upgrade(String title, String icon, int maxLevel, int baseCost, String description) {
        this.title = title;
        this.icon = icon;
        this.maxLevel = maxLevel;
        this.baseCost = baseCost;
        this.description = description;
    }

    /** Price to go from {@code level} to {@code level + 1}. */
    public int cost(int level) {
        return (int) (Math.round(baseCost * Math.pow(1.7, level) / 50.0) * 50);
    }

    public static Upgrade byId(String id) {
        for (Upgrade u : values()) if (u.name().equalsIgnoreCase(id)) return u;
        return null;
    }
}
