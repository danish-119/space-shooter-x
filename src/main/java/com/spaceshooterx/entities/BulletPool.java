package com.spaceshooterx.entities;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.gfx.BulletArt;
import com.spaceshooterx.gfx.Sprite;

import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/** Fixed pool of projectiles with swap-remove, so firing hundreds of shots allocates nothing. */
public final class BulletPool {
    private final Bullet[] items;
    private int count;

    public BulletPool(int capacity) {
        items = new Bullet[capacity];
        for (int i = 0; i < capacity; i++) items[i] = new Bullet();
    }

    /** Returns a fresh bullet or null if the pool is exhausted (the shot is simply skipped). */
    public Bullet obtain() {
        if (count >= items.length) return null;
        Bullet b = items[count++];
        b.reset();
        return b;
    }

    public int count() { return count; }

    public Bullet get(int i) { return items[i]; }

    /** Moves bullets; removes dead or off-screen ones. {@code timeScale} slows them (Chrono Field). */
    public void update(double dt, double timeScale) {
        double sdt = dt * timeScale;
        for (int i = 0; i < count; ) {
            Bullet b = items[i];
            if (b.alive) {
                if (b.accel != 0) {
                    double sp = Math.hypot(b.vx, b.vy);
                    if (sp > 0) {
                        double ns = sp + b.accel * sdt;
                        b.vx *= ns / sp;
                        b.vy *= ns / sp;
                    }
                }
                if (!b.homing && b.turnRate != 0) {
                    double c = Math.cos(b.turnRate * sdt), s = Math.sin(b.turnRate * sdt);
                    double nvx = b.vx * c - b.vy * s;
                    b.vy = b.vx * s + b.vy * c;
                    b.vx = nvx;
                }
                b.x += b.vx * sdt;
                b.y += b.vy * sdt;
                b.life -= sdt;
                if (b.life <= 0 || b.x < -60 || b.x > GameConfig.WIDTH + 60 || b.y < -80 || b.y > GameConfig.HEIGHT + 60) b.alive = false;
            }
            if (!b.alive) {
                int last = --count;
                items[i] = items[last];
                items[last] = b;
                continue;
            }
            i++;
        }
    }

    public void clear() { count = 0; }

    /** Kills every bullet; returns their positions (for "bullets turn into points" effects). */
    public List<double[]> clearCollect() {
        List<double[]> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) out.add(new double[] { items[i].x, items[i].y });
        count = 0;
        return out;
    }

    public void render(Graphics2D g, boolean enemy, boolean highContrast) {
        for (int i = 0; i < count; i++) {
            Bullet b = items[i];
            Sprite s = enemy ? BulletArt.enemy(b.style, highContrast) : BulletArt.player(b.style);
            boolean rotate = b.style == BulletArt.NEEDLE || b.style == BulletArt.SEEKER || b.style == BulletArt.MISSILE
                || b.style == BulletArt.SCATTER || b.style == BulletArt.PULSE || b.style == BulletArt.SHRAPNEL;
            if (rotate && (Math.abs(b.vx) > 1 || b.homing)) s.draw(g, s.frames[0], b.x, b.y, b.angle(), 1);
            else s.draw(g, s.frames[0], b.x, b.y, 0, b.style == BulletArt.PLASMA ? b.radius / 9.0 : 1);
        }
    }
}
