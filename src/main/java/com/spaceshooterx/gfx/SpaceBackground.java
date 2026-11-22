package com.spaceshooterx.gfx;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.save.Settings;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Layered, endlessly scrolling deep-space backdrop:
 * nebula tile (seamless SVG loop) -> far stars -> drifting planet -> mid stars -> near glints -> dust.
 * {@link #warp} speeds everything up with streaking stars for jump-in / jump-out moments.
 */
public final class SpaceBackground {
    private static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;

    private final Sprite tile;
    private final Sprite planet;
    private final Color tint;
    private double tileY;
    private double planetX, planetY;
    private final double planetSpeed;
    private double speed = 1, targetSpeed = 1;
    private double time;

    private final int nFar = 150, nMid = 70, nNear = 22, nDust = 18;
    private final double[] sx, sy, ssp, sbright;
    private final int[] slayer;
    private final double[] dx, dy, dsp, dsize;
    private final Random rnd = new Random(7);
    private final BufferedImage nearGlow;
    private final Color[] starColors;

    public SpaceBackground(String tileName, String planetName, Color tint) {
        this.tile = Assets.background(tileName);
        this.planet = planetName == null ? null : Assets.planet(planetName, 260);
        this.tint = tint;
        int n = nFar + nMid + nNear;
        sx = new double[n]; sy = new double[n]; ssp = new double[n]; sbright = new double[n]; slayer = new int[n];
        for (int i = 0; i < n; i++) {
            int layer = i < nFar ? 0 : (i < nFar + nMid ? 1 : 2);
            slayer[i] = layer;
            sx[i] = rnd.nextDouble() * W;
            sy[i] = rnd.nextDouble() * H;
            ssp[i] = switch (layer) { case 0 -> 14 + rnd.nextDouble() * 12; case 1 -> 40 + rnd.nextDouble() * 30; default -> 110 + rnd.nextDouble() * 70; };
            sbright[i] = 0.35 + rnd.nextDouble() * 0.65;
        }
        dx = new double[nDust]; dy = new double[nDust]; dsp = new double[nDust]; dsize = new double[nDust];
        for (int i = 0; i < nDust; i++) {
            dx[i] = rnd.nextDouble() * W; dy[i] = rnd.nextDouble() * H;
            dsp[i] = 260 + rnd.nextDouble() * 220; dsize[i] = 40 + rnd.nextDouble() * 80;
        }
        nearGlow = Assets.glow(new Color(200, 225, 255), 10);
        starColors = new Color[17];
        for (int i = 0; i <= 16; i++) starColors[i] = new Color(225, 235, 255, Math.min(255, 40 + i * 13));
        planetX = W * 0.86;
        planetY = H * 0.22;
        planetSpeed = 6;
        tileY = rnd.nextDouble() * 1920;
    }

    /** Smoothly change scroll speed; 1 = cruise, 6+ = warp streaks. */
    public void warp(double target) { targetSpeed = target; }

    public void setSpeedNow(double s) { speed = targetSpeed = s; }

    public double speed() { return speed; }

    public void update(double dt) {
        time += dt;
        speed += (targetSpeed - speed) * Math.min(1, dt * 2.2);
        tileY = (tileY + 16 * speed * dt) % 1920;
        for (int i = 0; i < sx.length; i++) {
            sy[i] += ssp[i] * speed * dt;
            if (sy[i] > H + 20) {
                sy[i] -= H + 40;
                sx[i] = rnd.nextDouble() * W;
            }
        }
        for (int i = 0; i < nDust; i++) {
            dy[i] += dsp[i] * speed * dt;
            if (dy[i] > H + 120) { dy[i] = -120; dx[i] = rnd.nextDouble() * W; }
        }
        if (planet != null) {
            planetY += planetSpeed * Math.min(speed, 3) * dt;
            if (planetY - planet.h / 2 > H + 40) {
                planetY = -planet.h / 2 - 300;
                planetX = rnd.nextBoolean() ? W * (0.06 + rnd.nextDouble() * 0.1) : W * (0.84 + rnd.nextDouble() * 0.1);
            }
        }
    }

    public void render(Graphics2D g, Settings.Quality q) {
        // nebula tile, two copies stacked for the seamless loop
        int ty = (int) Math.round(tileY);
        g.drawImage(tile.frames[0], 0, ty - 1920, W, 1920, null);
        g.drawImage(tile.frames[0], 0, ty, W, 1920, null);

        boolean streak = speed > 3.2;
        // far + mid stars
        for (int i = 0; i < nFar + nMid; i++) {
            int layer = slayer[i];
            if (q == Settings.Quality.LOW && layer == 0 && (i & 1) == 0) continue;
            double tw = layer == 0 ? 0.75 + 0.25 * Math.sin(time * 2 + i) : 1;
            int ci = (int) Math.round(sbright[i] * tw * (layer == 0 ? 10 : 16));
            g.setColor(starColors[Math.max(0, Math.min(16, ci))]);
            int s = layer == 0 ? 1 : 2;
            if (streak) {
                int len = (int) Math.min(90, ssp[i] * speed * 0.05);
                g.fillRect((int) sx[i], (int) sy[i] - len, s, len + s);
            } else {
                g.fillRect((int) sx[i], (int) sy[i], s, s);
            }
        }
        // planet between star layers
        if (planet != null) planet.drawAlpha(g, planetX, planetY, 0, 0, 1, 0.8f);
        // near glints
        for (int i = nFar + nMid; i < sx.length; i++) {
            if (streak) {
                g.setColor(starColors[16]);
                int len = (int) Math.min(160, ssp[i] * speed * 0.08);
                g.fillRect((int) sx[i], (int) sy[i] - len, 2, len);
            } else {
                double s = 6 + sbright[i] * 6;
                g.drawImage(nearGlow, (int) (sx[i] - s / 2), (int) (sy[i] - s / 2), (int) s, (int) s, null);
            }
        }
        // fast faint dust streaks for a sense of speed
        if (q == Settings.Quality.HIGH) {
            g.setColor(Theme.a(tint, 0.06 + Math.min(0.12, (speed - 1) * 0.03)));
            for (int i = 0; i < nDust; i++) {
                double len = dsize[i] * (0.8 + speed * 0.4);
                g.fillRect((int) dx[i], (int) dy[i], 1, (int) len);
            }
        }
    }
}
