package com.spaceshooterx.entities;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.EnemyKind;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.BulletArt;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Sprite;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;

/**
 * A Xyrr ship. Each kind enters along a path (drop-in, sweep, crossing or launch) and then runs its own
 * behaviour. All timing uses the enemy time scale so the Chrono Field ability slows them down.
 */
public final class Enemy {
    private static int nextId = 1;

    public enum Entry { DROP, SWEEP, CROSS, LAUNCH }

    public final int id = nextId++;
    public final EnemyKind kind;
    public double x, y;
    public double hp, maxHp;
    public final double radius;
    public boolean alive = true;
    /** Left the screen without being destroyed. */
    public boolean escaped;
    public double flash;
    public double stun;
    /** Set each frame when a Warden protects this ship. */
    public boolean warded;
    public double t;

    private final Entry entry;
    private double sx, sy, hx, hy, entryDur;
    private double[] path;     // cubic Bézier control points for SWEEP
    private boolean entering = true;
    private double act;        // time since entering finished
    private double fireTimer;
    private int burstLeft;
    private double burstTimer;
    private int phase;
    private double dvx, dvy, aimX, aimY;
    private Beam beam;
    private int launched;
    private final double sway;
    private final Sprite sprite, flashSprite;
    private boolean warpedIn;
    private double lastX = Double.NaN, tilt;

    public Enemy(EnemyKind kind, double hpScale, Entry entry) {
        this.kind = kind;
        this.entry = entry;
        this.maxHp = this.hp = kind.hp * hpScale;
        this.radius = kind.radius;
        this.sway = Math.random() * Math.PI * 2;
        this.sprite = Assets.enemy(kind);
        this.flashSprite = Assets.enemyFlash(kind);
    }

    // ------------------------------------------------------------------ entry setups

    public Enemy dropTo(double startX, double homeX, double homeY, double delay) {
        sx = startX; sy = -70 - delay * 260;
        hx = homeX; hy = homeY;
        x = sx; y = sy;
        entryDur = 1.3 + delay;
        return this;
    }

    public Enemy sweep(double[] bezier, double duration) {
        path = bezier;
        entryDur = duration;
        x = bezier[0]; y = bezier[1];
        return this;
    }

    public Enemy cross(boolean fromLeft, double yLine) {
        sx = fromLeft ? -80 : GameConfig.WIDTH + 80;
        hx = fromLeft ? GameConfig.WIDTH + 100 : -100;
        x = sx; y = yLine; hy = yLine;
        entryDur = 0;
        entering = false;
        return this;
    }

    public Enemy launch(double fromX, double fromY, double vx, double vy) {
        x = fromX; y = fromY;
        dvx = vx; dvy = vy;
        entryDur = 0.6;
        return this;
    }

    // ------------------------------------------------------------------ behaviour

    public void update(double dt, World w) {
        t += dt;
        flash = Math.max(0, flash - dt * 9);
        if (!warpedIn && y > -radius && x > -radius && x < GameConfig.WIDTH + radius) {
            warpedIn = true;
            w.particles.shockwave(x, y, radius * 1.6, new Color(255, 110, 90), 0.3);
        }
        if (!Double.isNaN(lastX) && dt > 0) {
            double vx = (x - lastX) / dt;
            tilt = Ease.approach(tilt, Math.max(-1, Math.min(1, vx / 380)), 8, dt);
        }
        lastX = x;
        if (stun > 0) {
            stun -= dt;
            y += 10 * dt;
            return;
        }
        if (entering) {
            updateEntry(dt, w);
            return;
        }
        act += dt;
        switch (kind) {
            case SCOUT -> scout(dt, w);
            case RAIDER -> raider(dt, w);
            case GUNSHIP -> gunship(dt, w);
            case DART -> dart(dt, w);
            case MINELAYER -> minelayer(dt, w);
            case LANCER -> lancer(dt, w);
            case CARRIER -> carrier(dt, w);
            case WARDEN -> warden(dt, w);
        }
        if (y > GameConfig.HEIGHT + 90 || y < -260 || x < -200 || x > GameConfig.WIDTH + 200) {
            alive = false;
            escaped = true;
        }
    }

    private void updateEntry(double dt, World w) {
        switch (entry) {
            case DROP -> {
                double p = Math.min(1, t / entryDur);
                double e = Ease.outCubic(p);
                x = Ease.lerp(sx, hx, e);
                y = Ease.lerp(sy, hy, e);
                if (p >= 1) entering = false;
            }
            case SWEEP -> {
                double p = Math.min(1, t / entryDur);
                double u = 1 - p;
                x = u * u * u * path[0] + 3 * u * u * p * path[2] + 3 * u * p * p * path[4] + p * p * p * path[6];
                y = u * u * u * path[1] + 3 * u * u * p * path[3] + 3 * u * p * p * path[5] + p * p * p * path[7];
                // sweepers shoot occasionally while flying the curve
                fireTimer -= dt;
                if (fireTimer <= 0 && y > 40 && y < GameConfig.HEIGHT * 0.6) {
                    fireTimer = w.fireInterval(2.6) * (0.7 + Math.random() * 0.8);
                    w.fireEnemyAimed(x, y + 14, 230, BulletArt.ORB, 10, 0);
                }
                if (p >= 1) { alive = false; escaped = true; }
            }
            case LAUNCH -> {
                x += dvx * dt;
                y += dvy * dt;
                dvx *= Math.exp(-2 * dt);
                dvy *= Math.exp(-2 * dt);
                if (t >= entryDur) { entering = false; hx = x; hy = Math.min(GameConfig.HEIGHT * 0.45, y + 60); }
            }
            case CROSS -> entering = false;
        }
    }

    private void scout(double dt, World w) {
        y += 55 * dt;
        x = hx + Math.sin(act * 1.6 + sway) * 70;
        fireTimer -= dt;
        if (fireTimer <= 0) {
            fireTimer = w.fireInterval(2.8) * (0.8 + Math.random() * 0.6);
            if (y < GameConfig.HEIGHT * 0.65) {
                w.fireEnemyAimed(x, y + 16, 240, BulletArt.ORB, 10, 0);
                SoundManager.playAt(Sfx.ENEMY_SHOT, x);
            }
        }
    }

    private void raider(double dt, World w) {
        x = hx + Math.sin(act * 0.9 + sway) * 180;
        x = Math.max(60, Math.min(GameConfig.WIDTH - 60, x));
        y = hy + Math.sin(act * 1.7) * 14 + Math.max(0, act - 14) * 160;
        burstTimer -= dt;
        if (burstLeft > 0 && burstTimer <= 0) {
            burstLeft--;
            burstTimer = 0.13;
            w.fireEnemyAimed(x, y + 22, 290, BulletArt.NEEDLE, 9, 0);
            SoundManager.playAt(Sfx.ENEMY_SHOT, x);
        }
        fireTimer -= dt;
        if (fireTimer <= 0 && act < 14) {
            fireTimer = w.fireInterval(2.6);
            burstLeft = 3;
        }
    }

    private void gunship(double dt, World w) {
        x = hx + Math.sin(act * 0.45 + sway) * 90;
        y = hy + Math.max(0, act - 22) * 90;
        fireTimer -= dt;
        if (fireTimer <= 0 && act < 22) {
            fireTimer = w.fireInterval(3.0);
            phase++;
            double base = w.angleToPlayer(x, y + 40);
            int n = 5 + Math.min(2, w.sectorIndex());
            for (int i = 0; i < n; i++) {
                double a = base + (i - (n - 1) / 2.0) * 0.17;
                w.fireEnemy(x, y + 44, a, 210, BulletArt.ORB, 11);
            }
            if (phase % 3 == 0 && w.sectorIndex() >= 2) {
                for (int i = 0; i < 14; i++) w.fireEnemy(x, y, i * Math.PI * 2 / 14 + act, 160, BulletArt.ORB_BIG, 14);
            }
            SoundManager.playAt(Sfx.ENEMY_SHOT_HEAVY, x);
        }
    }

    private void dart(double dt, World w) {
        switch (phase) {
            case 0 -> { // hover and pick a target
                y = hy + Math.sin(act * 6) * 3;
                if (act > 0.5) {
                    phase = 1;
                    act = 0;
                    aimX = w.player.x;
                    aimY = w.player.y;
                }
            }
            case 1 -> { // telegraph
                double tx = w.player.x, ty = w.player.y;
                aimX = Ease.lerp(aimX, tx, Math.min(1, dt * 3));
                aimY = Ease.lerp(aimY, ty, Math.min(1, dt * 3));
                if (act > 0.55) {
                    phase = 2;
                    double a = Math.atan2(aimY - y, aimX - x);
                    dvx = Math.cos(a) * 720;
                    dvy = Math.sin(a) * 720;
                    SoundManager.playAt(Sfx.DASH, x);
                }
            }
            default -> {
                x += dvx * dt;
                y += dvy * dt;
                w.particles.engineTrail(x, y - 18, new Color(255, 120, 60), 1.2);
            }
        }
    }

    private void minelayer(double dt, World w) {
        double dir = Math.signum(hx - sx);
        x += dir * 120 * dt;
        y = hy + Math.sin(act * 2 + sway) * 10;
        fireTimer -= dt;
        if (fireTimer <= 0 && x > 40 && x < GameConfig.WIDTH - 40) {
            fireTimer = w.fireInterval(1.15);
            w.addMine(x, y + 20, dir * 30, 60);
        }
        if ((dir > 0 && x > GameConfig.WIDTH + 90) || (dir < 0 && x < -90)) { alive = false; escaped = true; }
    }

    private void lancer(double dt, World w) {
        x = Ease.approach(x, beam != null && beam.charging() && beam.t < beam.chargeTime - 0.3 ? w.player.x : x, 1.4, dt);
        x = Math.max(60, Math.min(GameConfig.WIDTH - 60, x));
        y = hy + Math.sin(act * 1.2) * 8 + Math.max(0, act - 20) * 120;
        if (beam != null) {
            beam.x = x;
            beam.y = y + 34;
            if (beam.done) beam = null;
        }
        fireTimer -= dt;
        if (fireTimer <= 0 && beam == null && act < 20 && act > 0.6) {
            fireTimer = w.fireInterval(4.0);
            beam = w.addBeam(x, y + 34, Math.PI / 2, 14, 1.1, 0.7, 70, new Color(255, 61, 139));
        }
    }

    private void carrier(double dt, World w) {
        x = hx + Math.sin(act * 0.3 + sway) * 60;
        y = hy + Math.max(0, act - 30) * 60;
        fireTimer -= dt;
        if (fireTimer <= 0 && act < 30) {
            fireTimer = w.fireInterval(3.4);
            if (launched < 8) {
                for (int s = -1; s <= 1; s += 2) {
                    w.launchScout(x + s * 18, y + 50, s * 170, 140);
                    launched++;
                }
            }
            double base = w.angleToPlayer(x, y);
            for (int s = -1; s <= 1; s += 2) w.fireEnemy(x + s * 52, y + 30, base + s * 0.12, 200, BulletArt.ORB_BIG, 13);
            SoundManager.playAt(Sfx.ENEMY_SHOT_HEAVY, x);
        }
    }

    private void warden(double dt, World w) {
        x = hx + Math.sin(act * 0.6 + sway) * 120;
        y = hy + Math.sin(act * 1.1) * 12 + Math.max(0, act - 24) * 100;
        fireTimer -= dt;
        if (fireTimer <= 0 && act < 24) {
            fireTimer = w.fireInterval(2.8);
            w.fireEnemyAimed(x, y + 30, 170, BulletArt.ORB_BLUE, 12, 0);
            w.fireEnemyAimed(x, y + 30, 170, BulletArt.ORB_BLUE, 12, 0.25);
            w.fireEnemyAimed(x, y + 30, 170, BulletArt.ORB_BLUE, 12, -0.25);
        }
    }

    /** Wardens protect allies within this range. */
    public static final double WARD_RANGE = 250;

    public boolean isEntering() { return entering; }

    public boolean telegraphing() { return kind == EnemyKind.DART && phase == 1; }

    public Beam beam() { return beam; }

    // ------------------------------------------------------------------ render

    public void render(Graphics2D g, double time) {
        double wob = kind == EnemyKind.DART && phase == 1 ? (Math.random() - 0.5) * 3 : 0;
        double ang = kind == EnemyKind.CARRIER ? tilt * 0.06 : -tilt * 0.22; // ships face down: bank into the turn
        sprite.draw(g, sprite.frame(time + id), x + wob, y, ang, 1);
        if (flash > 0) flashSprite.drawAlpha(g, x, y, 0, ang, 1, (float) Math.min(0.85, flash));
        if (stun > 0) {
            g.setStroke(Draw.stroke(1.5));
            g.setColor(Theme.a(Theme.BLUE, 0.6 + 0.3 * Math.sin(time * 30)));
            for (int i = 0; i < 3; i++) {
                double a = time * 8 + i * 2.1, r = radius * 0.9;
                g.draw(new Line2D.Double(x + Math.cos(a) * r, y + Math.sin(a) * r, x + Math.cos(a + 0.6) * r * 0.6, y + Math.sin(a + 0.6) * r * 0.6));
            }
        }
        if (warded && kind != EnemyKind.WARDEN) {
            double r = radius + 10 + Math.sin(time * 5) * 2;
            g.setColor(Theme.a(new Color(80, 190, 255), 0.12));
            g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            g.setStroke(Draw.stroke(1.5));
            g.setColor(Theme.a(new Color(120, 210, 255), 0.6));
            g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        if (kind == EnemyKind.DART && phase == 1) {
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[] { 6, 8 }, (float) ((time * 60) % 14)));
            g.setColor(Theme.a(Theme.RED, 0.55 + 0.4 * Math.sin(time * 40)));
            g.draw(new Line2D.Double(x, y, aimX, aimY));
        }
        // health bar for tougher ships once damaged
        if (maxHp >= 70 && hp < maxHp) {
            double bw = Math.min(90, radius * 2.2), bx = x - bw / 2, by = y + radius + 8;
            g.setColor(Theme.a(Color.BLACK, 0.55));
            g.fillRect((int) bx - 1, (int) by - 1, (int) bw + 2, 5);
            g.setColor(warded ? Theme.BLUE : Theme.RED);
            g.fillRect((int) bx, (int) by, (int) (bw * Math.max(0, hp / maxHp)), 3);
        }
    }

    /** Renders the enemy's beam (drawn in a separate pass so beams sit above ships). */
    public void renderBeam(Graphics2D g, double time) {
        if (beam != null) beam.render(g, time);
    }
}
