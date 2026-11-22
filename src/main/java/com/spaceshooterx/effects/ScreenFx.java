package com.spaceshooterx.effects;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.save.Settings;

import java.awt.*;
import java.util.Random;

/**
 * Camera feel: trauma-based screen shake, colour flashes, hit-stop freezes and slow motion.
 * Respects the accessibility settings (shake strength, reduced flashes).
 */
public final class ScreenFx {
    private double trauma;
    private double flash;
    private Color flashColor = Color.WHITE;
    private double hitStop;
    private double slowMo, slowMoScale = 1;
    private double time;
    private double shakeX, shakeY;
    private final Random rnd = new Random();
    private Settings settings;

    public void setSettings(Settings s) { settings = s; }

    public void shake(double amount) {
        trauma = Math.min(1, trauma + amount);
        // every camera impact is also felt through the controller (no-op without a pad)
        if (amount >= 0.1) {
            var app = com.spaceshooterx.engine.GameApp.get();
            if (app != null) app.input().rumble(Math.min(1, amount * 1.1), Math.min(1, amount * 0.7), 0.12 + amount * 0.35);
        }
    }

    public void flash(Color c, double amount) {
        double cap = settings != null && settings.reduceFlashes ? 0.12 : 0.55;
        flashColor = c;
        flash = Math.min(cap, Math.max(flash, amount));
    }

    /** Freezes gameplay for a few frames to sell a heavy impact. */
    public void hitStop(double seconds) { hitStop = Math.max(hitStop, seconds); }

    public void slowMo(double seconds, double scale) {
        slowMo = Math.max(slowMo, seconds);
        slowMoScale = scale;
    }

    /** Returns the simulation time scale for this frame (0 during hit-stop). */
    public double update(double dt) {
        time += dt;
        trauma = Math.max(0, trauma - dt * 1.6);
        flash = Math.max(0, flash - dt * 2.6);
        double s = trauma * trauma * (settings == null ? 1 : settings.shake.scale) * 14;
        shakeX = (noise(time * 31) ) * s;
        shakeY = (noise(time * 29 + 50)) * s;
        if (hitStop > 0) {
            hitStop -= dt;
            return 0;
        }
        if (slowMo > 0) {
            slowMo -= dt;
            return slowMoScale;
        }
        return 1;
    }

    private double noise(double t) {
        return Math.sin(t) * 0.6 + Math.sin(t * 2.3 + 1.7) * 0.3 + (rnd.nextDouble() - 0.5) * 0.2;
    }

    public double shakeX() { return shakeX; }
    public double shakeY() { return shakeY; }

    public void renderFlash(Graphics2D g) {
        if (flash <= 0.005) return;
        g.setColor(Theme.a(flashColor, flash));
        g.fillRect(-20, -20, GameConfig.WIDTH + 40, GameConfig.HEIGHT + 40);
    }

    public void reset() {
        trauma = flash = hitStop = slowMo = 0;
    }
}
