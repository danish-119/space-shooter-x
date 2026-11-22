package com.spaceshooterx.entities;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;

/**
 * A charged energy beam: a thin warning line while charging, then a thick damaging beam.
 * Used by Lancers and several bosses. The owner may keep moving the origin and angle every frame.
 */
public final class Beam {
    public double x, y, angle = Math.PI / 2;
    public double width;
    public final double chargeTime, fireTime;
    public double t;
    public double damagePerSec;
    public boolean done;
    private final Color color;
    private boolean fired;

    public Beam(double x, double y, double width, double chargeTime, double fireTime, double damagePerSec, Color color) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.chargeTime = chargeTime;
        this.fireTime = fireTime;
        this.damagePerSec = damagePerSec;
        this.color = color;
        SoundManager.playAt(Sfx.LASER_CHARGE, x);
    }

    public boolean firing() { return t >= chargeTime && t < chargeTime + fireTime; }

    public boolean charging() { return t < chargeTime; }

    public void update(double dt) {
        t += dt;
        if (!fired && t >= chargeTime) {
            fired = true;
            SoundManager.playAt(Sfx.LASER_FIRE, x);
        }
        if (t >= chargeTime + fireTime) done = true;
    }

    /** Distance from a point to the beam's centre line (only in front of the emitter). */
    public double distanceTo(double px, double py) {
        double dx = Math.cos(angle), dy = Math.sin(angle);
        double rx = px - x, ry = py - y;
        double along = rx * dx + ry * dy;
        if (along < 0) return Double.MAX_VALUE;
        return Math.abs(rx * dy - ry * dx);
    }

    public void render(Graphics2D g, double time) {
        AffineTransform saved = g.getTransform();
        g.translate(x, y);
        g.rotate(angle - Math.PI / 2);
        double len = GameConfig.HEIGHT * 2;
        if (charging()) {
            double p = t / chargeTime;
            g.setColor(Theme.a(color, 0.25 + 0.5 * p * (0.6 + 0.4 * Math.sin(time * 40))));
            g.setStroke(new BasicStroke((float) (1 + p * 2), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 4, new float[] { 14, 10 }, (float) (24 - (time * 120) % 24)));
            g.drawLine(0, 0, 0, (int) len);
            double r = 6 + p * 14;
            g.setColor(Theme.a(color, 0.6 * p));
            g.fillOval((int) -r, (int) -r, (int) (r * 2), (int) (r * 2));
        } else if (firing()) {
            double ft = (t - chargeTime) / fireTime;
            double k = ft < 0.12 ? ft / 0.12 : (ft > 0.8 ? (1 - ft) / 0.2 : 1);
            double w = width * k * (0.9 + 0.1 * Math.sin(time * 60));
            g.setColor(Theme.a(color, 0.25));
            g.fill(new Rectangle2D.Double(-w * 1.6, 0, w * 3.2, len));
            g.setColor(Theme.a(color, 0.75));
            g.fill(new Rectangle2D.Double(-w / 2, 0, w, len));
            g.setColor(Theme.a(Color.WHITE, 0.95));
            g.fill(new Rectangle2D.Double(-w / 5, 0, w / 2.5, len));
            g.setColor(Theme.a(Color.WHITE, 0.9));
            g.fillOval((int) (-w), (int) (-w), (int) (w * 2), (int) (w * 2));
            g.setStroke(Draw.stroke(1));
        }
        g.setTransform(saved);
    }
}
