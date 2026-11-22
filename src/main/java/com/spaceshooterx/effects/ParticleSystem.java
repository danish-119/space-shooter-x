package com.spaceshooterx.effects;

import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Sprite;
import com.spaceshooterx.save.Settings;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Fixed-capacity particle pool stored as parallel arrays (no per-particle objects, no garbage while playing).
 * Glow particles are drawn with cached pre-blurred dot images, so even hundreds of them stay cheap.
 */
public final class ParticleSystem {
    public static final int SPARK = 0, GLOW = 1, SMOKE = 2, RING = 3, DEBRIS = 4;

    private final int cap;
    private final float[] x, y, vx, vy, life, maxLife, size, endSize, drag, rot, vrot;
    private final byte[] type;
    private final Color[] color;
    private int count;
    private final Random rnd = new Random();
    private final Map<Integer, BufferedImage> glowCache = new HashMap<>();
    private double budget = 1.0;
    private final Ellipse2D.Float ring = new Ellipse2D.Float();
    private final int[] dpx = new int[4], dpy = new int[4];

    public ParticleSystem(int capacity) {
        cap = capacity;
        x = new float[cap]; y = new float[cap]; vx = new float[cap]; vy = new float[cap];
        life = new float[cap]; maxLife = new float[cap]; size = new float[cap]; endSize = new float[cap];
        drag = new float[cap]; rot = new float[cap]; vrot = new float[cap];
        type = new byte[cap];
        color = new Color[cap];
    }

    /** Scales how many particles effects emit (graphics quality setting). */
    public void setQuality(Settings.Quality q) {
        budget = switch (q) { case LOW -> 0.35; case MEDIUM -> 0.7; case HIGH -> 1.0; };
    }

    public int count() { return count; }

    public void clear() { count = 0; }

    private int n(int requested) { return Math.max(1, (int) Math.round(requested * budget)); }

    public void spawn(int t, double px, double py, double pvx, double pvy, double lifeS, double sz, double endSz,
                      double dragPerSec, Color c) {
        if (count >= cap) return;
        int i = count++;
        type[i] = (byte) t;
        x[i] = (float) px; y[i] = (float) py; vx[i] = (float) pvx; vy[i] = (float) pvy;
        life[i] = maxLife[i] = (float) lifeS;
        size[i] = (float) sz; endSize[i] = (float) endSz;
        drag[i] = (float) dragPerSec;
        rot[i] = (float) (rnd.nextDouble() * Math.PI * 2);
        vrot[i] = (float) ((rnd.nextDouble() - 0.5) * 12);
        color[i] = c;
    }

    public void update(double dt) {
        float fdt = (float) dt;
        for (int i = 0; i < count; ) {
            life[i] -= fdt;
            if (life[i] <= 0) {
                int last = --count;
                if (i != last) copy(last, i);
                continue;
            }
            float k = (float) Math.exp(-drag[i] * dt);
            vx[i] *= k;
            vy[i] *= k;
            x[i] += vx[i] * fdt;
            y[i] += vy[i] * fdt;
            rot[i] += vrot[i] * fdt;
            i++;
        }
    }

    private void copy(int from, int to) {
        type[to] = type[from]; x[to] = x[from]; y[to] = y[from]; vx[to] = vx[from]; vy[to] = vy[from];
        life[to] = life[from]; maxLife[to] = maxLife[from]; size[to] = size[from]; endSize[to] = endSize[from];
        drag[to] = drag[from]; rot[to] = rot[from]; vrot[to] = vrot[from]; color[to] = color[from];
    }

    private BufferedImage glowFor(Color c) {
        int key = c.getRGB();
        BufferedImage img = glowCache.get(key);
        if (img == null) {
            img = Assets.glow(new Color(c.getRed(), c.getGreen(), c.getBlue()), 32);
            glowCache.put(key, img);
        }
        return img;
    }

    /** Pre-creates glow images for the given colours (avoids a hitch on the first explosion). */
    public void prewarm(Color... cs) { for (Color c : cs) glowFor(c); }

    public void render(Graphics2D g) {
        Composite saved = g.getComposite();
        Stroke savedStroke = g.getStroke();
        // smoke first (behind), then everything else
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < count; i++) {
                boolean smoke = type[i] == SMOKE;
                if ((pass == 0) != smoke) continue;
                float t = 1 - life[i] / maxLife[i];
                float s = size[i] + (endSize[i] - size[i]) * t;
                float a = 1 - t;
                switch (type[i]) {
                    case SPARK -> {
                        g.setComposite(Sprite.Alpha.get(a));
                        g.setColor(color[i]);
                        g.setStroke(com.spaceshooterx.gfx.Draw.stroke(Math.max(1, s)));
                        float len = 0.035f;
                        g.drawLine((int) x[i], (int) y[i], (int) (x[i] - vx[i] * len), (int) (y[i] - vy[i] * len));
                    }
                    case GLOW -> {
                        g.setComposite(Sprite.Alpha.get(a * a));
                        float d = s * 2;
                        g.drawImage(glowFor(color[i]), (int) (x[i] - d / 2), (int) (y[i] - d / 2), (int) d, (int) d, null);
                    }
                    case SMOKE -> {
                        g.setComposite(Sprite.Alpha.get(a * 0.5));
                        g.setColor(color[i]);
                        ring.setFrame(x[i] - s, y[i] - s, s * 2, s * 2);
                        g.fill(ring);
                    }
                    case RING -> {
                        g.setComposite(Sprite.Alpha.get(a));
                        g.setColor(color[i]);
                        g.setStroke(com.spaceshooterx.gfx.Draw.stroke(Math.max(1, 6 * a)));
                        ring.setFrame(x[i] - s, y[i] - s, s * 2, s * 2);
                        g.draw(ring);
                    }
                    case DEBRIS -> {
                        g.setComposite(Sprite.Alpha.get(Math.min(1, a * 1.5)));
                        g.setColor(color[i]);
                        int ds = Math.max(2, (int) s);
                        double c = Math.cos(rot[i]), sn = Math.sin(rot[i]);
                        for (int k = 0; k < 4; k++) {
                            double ang = k * Math.PI / 2;
                            double ox = Math.cos(ang) * ds * (k % 2 == 0 ? 1 : 0.5), oy = Math.sin(ang) * ds * (k % 2 == 0 ? 1 : 0.5);
                            dpx[k] = (int) (x[i] + ox * c - oy * sn);
                            dpy[k] = (int) (y[i] + ox * sn + oy * c);
                        }
                        g.fillPolygon(dpx, dpy, 4);
                    }
                    default -> { }
                }
            }
        }
        g.setComposite(saved);
        g.setStroke(savedStroke);
    }

    // ------------------------------------------------------------------ effect recipes

    private double r() { return rnd.nextDouble(); }

    /** Bullet impact: a few sparks and a small flash. */
    public void impact(double px, double py, Color c) {
        spawn(GLOW, px, py, 0, 0, 0.12, 10, 18, 0, c);
        for (int k = 0; k < n(5); k++) {
            double a = r() * Math.PI * 2, sp = 120 + r() * 260;
            spawn(SPARK, px, py, Math.cos(a) * sp, Math.sin(a) * sp, 0.15 + r() * 0.15, 1.5, 1, 6, c);
        }
    }

    /** Ship explosion scaled by {@code power} (1 = small fighter, 3 = heavy, 6+ = boss chunk). */
    public void explosion(double px, double py, double power, Color c1, Color c2) {
        int sparks = n((int) (14 * power)), glows = n((int) (6 * power)), smoke = n((int) (5 * power)), debris = n((int) (5 * power));
        spawn(GLOW, px, py, 0, 0, 0.25, 20 * power, 50 * power, 0, Color.WHITE);
        spawn(RING, px, py, 0, 0, 0.35 + 0.05 * power, 8, 40 * power, 0, c1);
        for (int k = 0; k < glows; k++) {
            double a = r() * Math.PI * 2, sp = (40 + r() * 140) * Math.sqrt(power);
            spawn(GLOW, px, py, Math.cos(a) * sp, Math.sin(a) * sp, 0.3 + r() * 0.4, 10 + r() * 14 * power, 2, 3, r() < 0.5 ? c1 : c2);
        }
        for (int k = 0; k < sparks; k++) {
            double a = r() * Math.PI * 2, sp = (180 + r() * 420) * (0.7 + power * 0.15);
            spawn(SPARK, px, py, Math.cos(a) * sp, Math.sin(a) * sp, 0.25 + r() * 0.45, 2, 1, 3.5, r() < 0.6 ? c1 : Color.WHITE);
        }
        for (int k = 0; k < smoke; k++) {
            double a = r() * Math.PI * 2, sp = 20 + r() * 70 * power;
            spawn(SMOKE, px, py, Math.cos(a) * sp, Math.sin(a) * sp + 30, 0.6 + r() * 0.6, 6 + r() * 6 * power, 18 + 12 * power, 2,
                new Color(40, 30, 55));
        }
        for (int k = 0; k < debris; k++) {
            double a = r() * Math.PI * 2, sp = 100 + r() * 260;
            spawn(DEBRIS, px, py, Math.cos(a) * sp, Math.sin(a) * sp, 0.6 + r() * 0.7, 2 + r() * 3, 2, 1.5, new Color(110, 80, 130));
        }
    }

    public void shockwave(double px, double py, double radius, Color c, double seconds) {
        spawn(RING, px, py, 0, 0, seconds, 10, radius, 0, c);
        spawn(GLOW, px, py, 0, 0, seconds * 0.6, radius * 0.3, radius * 0.9, 0, c);
    }

    public void engineTrail(double px, double py, Color c, double strength) {
        if (r() > 0.55 * budget * strength + 0.1) return;
        spawn(GLOW, px + (r() - 0.5) * 6, py, (r() - 0.5) * 20, 140 + r() * 120, 0.18 + r() * 0.12, 6 * strength, 1, 1, c);
    }

    public void sparkle(double px, double py, Color c, int amount) {
        for (int k = 0; k < n(amount); k++) {
            double a = r() * Math.PI * 2, sp = 40 + r() * 160;
            spawn(GLOW, px, py, Math.cos(a) * sp, Math.sin(a) * sp, 0.4 + r() * 0.4, 4 + r() * 4, 1, 3, c);
        }
    }

    /** Streaks pulled into a point (pickup collection, charging). */
    public void implode(double px, double py, Color c, double radius, int amount) {
        for (int k = 0; k < n(amount); k++) {
            double a = r() * Math.PI * 2, d = radius * (0.6 + r() * 0.4);
            double sx = px + Math.cos(a) * d, sy = py + Math.sin(a) * d;
            double t = 0.25 + r() * 0.1;
            spawn(SPARK, sx, sy, (px - sx) / t, (py - sy) / t, t, 2, 1, 0, c);
        }
    }

    public void smokePuff(double px, double py) {
        spawn(SMOKE, px + (r() - 0.5) * 20, py + (r() - 0.5) * 20, (r() - 0.5) * 30, 40 + r() * 30, 0.8, 6, 20, 1.5, new Color(50, 40, 60));
    }

    public static Color shade(Color c, double k) {
        return new Color((int) Math.min(255, c.getRed() * k), (int) Math.min(255, c.getGreen() * k), (int) Math.min(255, c.getBlue() * k));
    }
}
