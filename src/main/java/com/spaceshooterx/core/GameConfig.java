package com.spaceshooterx.core;

/** Global constants. Gameplay tuning lives with the data definitions in {@code com.spaceshooterx.data}. */
public final class GameConfig {
    private GameConfig() { }

    public static final String TITLE = "Space Shooter X";
    public static final String SUBTITLE = "Galactic Defense";
    public static final String VERSION = "2.0.0";

    /** Virtual resolution: every screen is laid out in this coordinate space and scaled to the window. */
    public static final int WIDTH = 1280;
    public static final int HEIGHT = 720;

    /** Fixed simulation rate. */
    public static final int TICKS_PER_SECOND = 60;
    public static final double DT = 1.0 / TICKS_PER_SECOND;
}
