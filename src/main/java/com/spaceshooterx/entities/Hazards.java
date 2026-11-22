package com.spaceshooterx.entities;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Sprite;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;

/** Environmental hazards and pickups: small data holders with their own update/render. */
public final class Hazards {
    private Hazards() { }

    private static int nextId = 1_000_000;

    /** Drifting rock that splits into smaller pieces when destroyed. */
    public static final class Asteroid {
        public final int id = nextId++;
        public double x, y, vx, vy, rot, vrot, hp, radius;
        public final int size; // 0 large, 1 medium, 2 small
        public final int variant;
        public double flash;
        public boolean alive = true;
        private final Sprite sprite;

        public Asteroid(double x, double y, double vx, double vy, int size, int variant, double hpScale) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy;
            this.size = size;
            this.variant = variant;
            int px = switch (size) { case 0 -> 84; case 1 -> 56; default -> 34; };
            radius = px * 0.42;
            hp = (size == 0 ? 70 : size == 1 ? 30 : 12) * hpScale;
            Random r = new Random();
            rot = r.nextDouble() * Math.PI * 2;
            vrot = (r.nextDouble() - 0.5) * 2.2;
            sprite = Assets.asteroid(variant, px);
        }

        public void update(double dt) {
            x += vx * dt; y += vy * dt; rot += vrot * dt;
            flash = Math.max(0, flash - dt * 8);
            if (y > GameConfig.HEIGHT + 90 || x < -120 || x > GameConfig.WIDTH + 120) alive = false;
        }

        public double contactDamage() { return size == 0 ? 22 : size == 1 ? 14 : 8; }

        public void render(Graphics2D g, double time) {
            sprite.draw(g, sprite.frames[0], x, y, rot, 1);
            if (flash > 0) {
                g.setColor(Theme.a(Color.WHITE, flash * 0.5));
                g.fill(new Ellipse2D.Double(x - radius, y - radius, radius * 2, radius * 2));
            }
        }
    }

    /** Proximity mine: arms, then beeps and bursts into shrapnel when the player comes close. */
    public static final class Mine {
        public final int id = nextId++;
        public double x, y, vx, vy, hp = 14, t;
        public double trigger = -1;
        public boolean alive = true;
        public static final double RADIUS = 16, SENSE = 95, FUSE = 0.55;

        public Mine(double x, double y, double vx, double vy) { this.x = x; this.y = y; this.vx = vx; this.vy = vy; }

        public void update(double dt) {
            t += dt;
            x += vx * dt; y += vy * dt;
            vx *= Math.exp(-0.8 * dt);
            vy += (40 - vy) * Math.min(1, dt * 0.8);
            if (trigger >= 0) trigger += dt;
            if (y > GameConfig.HEIGHT + 60) alive = false;
        }

        public boolean armed() { return t > 0.7; }

        public void render(Graphics2D g, double time) {
            Sprite s = Assets.mine();
            s.draw(g, x, y, time * (trigger >= 0 ? 3 : 1));
            if (trigger >= 0) {
                double p = trigger / FUSE;
                g.setStroke(Draw.stroke(2));
                g.setColor(Theme.a(Theme.RED, 0.4 + 0.5 * Math.sin(time * 50)));
                double r = SENSE * (0.5 + 0.5 * p);
                g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            }
        }
    }

    /** Ion storm lightning column: glows as a warning, then strikes. */
    public static final class IonStrike {
        public final double x, width;
        public double t;
        public static final double WARN = 1.15, STRIKE = 0.32;
        public boolean struck, done;
        private final long seed = new Random().nextLong();

        public IonStrike(double x, double width) { this.x = x; this.width = width; }

        public boolean active() { return t >= WARN && t < WARN + STRIKE; }

        public void update(double dt) {
            t += dt;
            if (t >= WARN + STRIKE) done = true;
        }

        public void render(Graphics2D g, double time) {
            int h = GameConfig.HEIGHT;
            if (t < WARN) {
                double p = t / WARN;
                g.setColor(Theme.a(Theme.CYAN, 0.05 + 0.12 * p + 0.06 * Math.sin(time * 30)));
                g.fill(new Rectangle2D.Double(x - width / 2, 0, width, h));
                g.setStroke(Draw.stroke(1.5));
                g.setColor(Theme.a(Theme.CYAN, 0.3 + 0.5 * p));
                g.drawLine((int) (x - width / 2), 0, (int) (x - width / 2), h);
                g.drawLine((int) (x + width / 2), 0, (int) (x + width / 2), h);
                Assets.drawIcon(g, "warning", x - 14, 70, 28, Theme.a(Theme.CYAN, 0.5 + 0.5 * p));
            } else if (!done) {
                double k = 1 - (t - WARN) / STRIKE;
                g.setColor(Theme.a(new Color(180, 240, 255), 0.35 * k));
                g.fill(new Rectangle2D.Double(x - width / 2, 0, width, h));
                Random r = new Random(seed + (long) (time * 30));
                for (int bolt = 0; bolt < 2; bolt++) {
                    Path2D.Double p = new Path2D.Double();
                    double bx = x;
                    p.moveTo(bx, 0);
                    for (int yy = 0; yy <= h; yy += 36) {
                        bx = x + (r.nextDouble() - 0.5) * width * 0.8;
                        p.lineTo(bx, yy);
                    }
                    g.setStroke(Draw.stroke(6));
                    g.setColor(Theme.a(Theme.CYAN, 0.5 * k));
                    g.draw(p);
                    g.setStroke(Draw.stroke(2));
                    g.setColor(Theme.a(Color.WHITE, k));
                    g.draw(p);
                }
            }
        }
    }

    /** A roaming vortex that pulls the player toward its core. */
    public static final class GravityWell {
        public double x, y, vx, vy, life, strength;
        public static final double CORE = 38;
        private double t;

        public GravityWell(double x, double y, double vx, double vy, double life, double strength) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.life = life; this.strength = strength;
        }

        public void update(double dt) {
            t += dt;
            life -= dt;
            x += vx * dt; y += vy * dt;
            if (x < 140 || x > GameConfig.WIDTH - 140) vx = -vx;
            if (y < 120 || y > GameConfig.HEIGHT - 260) vy = -vy;
        }

        public double fade() { return Math.min(1, Math.min(t / 1.2, life / 1.2)); }

        public void render(Graphics2D g, double time) {
            double f = fade();
            for (int i = 0; i < 4; i++) {
                double r = 50 + i * 42 + ((time * 40) % 42);
                g.setStroke(Draw.stroke(2));
                g.setColor(Theme.a(Theme.VIOLET, f * 0.35 * (1 - i / 4.0)));
                g.draw(new Ellipse2D.Double(x - r, y - r * 0.9, r * 2, r * 1.8));
            }
            for (int arm = 0; arm < 3; arm++) {
                Path2D.Double p = new Path2D.Double();
                for (int k = 0; k <= 24; k++) {
                    double a = time * 2.4 + arm * Math.PI * 2 / 3 + k * 0.22;
                    double r = 160 - k * 5.5;
                    double px = x + Math.cos(a) * r, py = y + Math.sin(a) * r * 0.9;
                    if (k == 0) p.moveTo(px, py); else p.lineTo(px, py);
                }
                g.setStroke(Draw.stroke(2.5));
                g.setColor(Theme.a(new Color(200, 120, 255), 0.45 * f));
                g.draw(p);
            }
            g.drawImage(Assets.glow(new Color(220, 120, 255), 100), (int) (x - 50), (int) (y - 50), 100, 100, null);
            g.setColor(Theme.a(Color.BLACK, 0.95 * f));
            g.fill(new Ellipse2D.Double(x - CORE * 0.7, y - CORE * 0.7, CORE * 1.4, CORE * 1.4));
            g.setStroke(Draw.stroke(2));
            g.setColor(Theme.a(new Color(255, 180, 255), 0.9 * f));
            g.draw(new Ellipse2D.Double(x - CORE * 0.7, y - CORE * 0.7, CORE * 1.4, CORE * 1.4));
        }
    }

    /** Collectable: credits, power cores, shields, repairs... */
    public static final class Pickup {
        public final com.spaceshooterx.data.PickupKind kind;
        public double x, y, vx, vy, t;
        public int value;
        public boolean alive = true, magnet;
        public static final double LIFE = 13;

        public Pickup(com.spaceshooterx.data.PickupKind kind, double x, double y, double vx, double vy, int value) {
            this.kind = kind; this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.value = value;
        }

        public void update(double dt, double px, double py, double magnetR, boolean playerAlive) {
            t += dt;
            double dx = px - x, dy = py - y;
            double d = Math.hypot(dx, dy);
            if (playerAlive && (magnet || d < magnetR)) {
                magnet = true;
                double sp = 380 + t * 200;
                vx = dx / Math.max(1, d) * sp;
                vy = dy / Math.max(1, d) * sp;
            } else {
                vx *= Math.exp(-2.2 * dt);
                vy += (70 - vy) * Math.min(1, dt * 1.5);
            }
            x += vx * dt; y += vy * dt;
            if (t > LIFE || y > GameConfig.HEIGHT + 40) alive = false;
        }

        public void render(Graphics2D g, double time) {
            Sprite s = Assets.pickup(kind);
            boolean blink = t > LIFE - 3 && ((int) (t * 8) % 2 == 0);
            double bob = kind == com.spaceshooterx.data.PickupKind.CREDIT ? 0 : Math.sin(t * 4) * 3;
            s.drawAlpha(g, x, y + bob, t + x * 0.01, 0, value >= 25 && kind == com.spaceshooterx.data.PickupKind.CREDIT ? 1.35 : 1, blink ? 0.35f : 1f);
        }
    }

    /** One-shot explosion flipbook. */
    public static final class Blast {
        public final double x, y;
        public final int size;
        public double t;
        public final double dur;

        public Blast(double x, double y, int size, double dur) { this.x = x; this.y = y; this.size = size; this.dur = dur; }

        public boolean done() { return t >= dur; }

        public void render(Graphics2D g) {
            Sprite s = Assets.explosion(size);
            s.draw(g, s.frameAt(t / dur), x, y, 0, 1);
        }
    }
}
