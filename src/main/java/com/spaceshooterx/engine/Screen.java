package com.spaceshooterx.engine;

import java.awt.Graphics2D;

/**
 * One state of the game (menu, hangar, gameplay, pause overlay, dialog...).
 *
 * Screens live on a stack managed by {@link ScreenManager}. Every screen on the stack is updated each tick so
 * backgrounds keep animating, but only the top one has {@link #focused} set and should read input.
 */
public abstract class Screen {
    protected final GameApp app;
    /** True when this is the top screen and may read input. */
    protected boolean focused;
    /** Seconds since the screen was entered. */
    protected double time;

    protected Screen(GameApp app) { this.app = app; }

    public void enter() { }

    public void exit() { }

    /** Called when the screen becomes the top again after an overlay closed. */
    public void resume() { }

    public abstract void update(double dt);

    public abstract void render(Graphics2D g);

    /** Overlays draw on top of the screen below (pause menu, dialogs). */
    public boolean overlay() { return false; }

    /** Music track to play while this screen is on top, or null to keep the current one. */
    public com.spaceshooterx.audio.Music music() { return null; }

    /** The game window lost focus. */
    public void focusLost() { }

    final void tick(double dt, boolean top) {
        focused = top;
        time += dt;
        update(dt);
    }

    public boolean isFocused() { return focused; }
}
