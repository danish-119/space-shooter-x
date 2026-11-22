package com.spaceshooterx.entities;

/**
 * A projectile. Instances are pooled and recycled by {@link BulletPool}; never hold on to one after it dies.
 */
public final class Bullet {
    public double x, y, vx, vy;
    public double radius;
    public double damage;
    public double life;
    public int style;
    /** Remaining extra targets a piercing shot may pass through. */
    public int pierce;
    public boolean homing;
    public double turnRate;
    public double speed;
    public boolean alive;
    /** Ids of the last targets hit, so a piercing shot never damages the same target twice. */
    public final int[] hitIds = new int[6];
    public int hitCount;
    /** Gentle acceleration (some enemy patterns start slow and speed up). */
    public double accel;

    void reset() {
        x = y = vx = vy = radius = damage = life = turnRate = speed = accel = 0;
        style = 0;
        pierce = 0;
        homing = false;
        alive = true;
        hitCount = 0;
    }

    public boolean alreadyHit(int id) {
        for (int i = 0; i < hitCount; i++) if (hitIds[i] == id) return true;
        return false;
    }

    public void markHit(int id) {
        if (hitCount < hitIds.length) hitIds[hitCount++] = id;
    }

    public double angle() { return Math.atan2(vy, vx) + Math.PI / 2; }
}
