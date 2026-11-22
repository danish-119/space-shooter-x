package com.spaceshooterx.data;

/** Environmental hazard families, one or two per sector. */
public enum Hazard {
    ASTEROIDS("Asteroid Field", "Drifting rock that splits when shot. Hitting it hurts."),
    MINEFIELD("Minefield", "Proximity mines that burst into shrapnel. Shoot them from a distance."),
    ION_STORM("Ion Storm", "Lightning strikes the marked columns a moment after they glow. Step out."),
    GRAVITY_WELL("Gravity Well", "A roaming vortex that drags your ship toward its burning core.");

    public final String title;
    public final String description;

    Hazard(String title, String description) {
        this.title = title;
        this.description = description;
    }
}
