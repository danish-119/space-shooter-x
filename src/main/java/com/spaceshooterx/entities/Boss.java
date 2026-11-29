package com.spaceshooterx.entities;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.BossKind;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.BulletArt;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Sprite;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Sector bosses. Each has three phases (100-66%, 66-33%, 33-0%) with its own attack rotation; phase
 * changes clear the sky, flash and escalate. Omega additionally hides behind orbiting shield drones.
 */
public final class Boss {
    public final BossKind kind;
    public double x = GameConfig.WIDTH / 2.0, y = -220;
    public double hp, maxHp;
    public int phase;
    public boolean alive = true;
    public boolean dying;
    public double deathT;
    public double flash;
    public double t;
    private double moveT;
    private boolean entering = true;
    private double invuln;
    private int attack;
    private double attackT, pauseT = 1.0, fireT, fireT2;
    private double spin;
    private final List<Beam> beams = new ArrayList<>();
    private final Sprite sprite, flashSprite;

    // Hive Queen charge
    private int chargeState;
    private double chargeX, homeY = 170;

    public final List<Node> nodes = new ArrayList<>();
    private boolean nodesRespawned;

    /** Omega shield drone. */
    public static final class Node {
        public final int id;
        public double x, y, hp, maxHp, angle, flash, fireT;
        public boolean alive = true;
        Node(int id, double hp, double angle) { this.id = id; this.hp = this.maxHp = hp; this.angle = angle; fireT = 1 + angle; }
        public static final double RADIUS = 30;
    }

    public Boss(BossKind kind, double hpScale) {
        this.kind = kind;
        this.maxHp = this.hp = kind.hp * hpScale;
        this.sprite = Assets.boss(kind);
        this.flashSprite = Assets.bossFlash(kind);
        if (kind == BossKind.OMEGA) spawnNodes(4, hpScale);
    }

    private void spawnNodes(int n, double hpScale) {
        nodes.clear();
        for (int i = 0; i < n; i++) nodes.add(new Node(-100 - i, 1600 * hpScale, i * Math.PI * 2 / n));
    }

    public boolean shielded() {
        if (kind != BossKind.OMEGA) return false;
        for (Node n : nodes) if (n.alive) return true;
        return false;
    }

    /**
     * True while shots only spark off the hull. A boss becomes hittable as soon as it is nearly in position on screen
     * (the last stretch of its entrance), so the player is never firing into something that cannot be hurt for long.
     */
    public boolean invulnerable() { return (entering && y < homeY - 70) || invuln > 0 || dying || shielded(); }

    public boolean entering() { return entering; }

    public double hpFrac() { return Math.max(0, hp / maxHp); }

    public List<Beam> beams() { return beams; }

    private double rx(double dx) { return x + dx * kind.size / 256.0; }
    private double ry(double dy) { return y + dy * kind.size / 256.0; }

    // ------------------------------------------------------------------ update

    public void update(double dt, World w) {
        t += dt;
        flash = Math.max(0, flash - dt * 8);
        for (int i = beams.size() - 1; i >= 0; i--) if (beams.get(i).done) beams.remove(i);
        if (dying) {
            deathT += dt;
            if (Math.random() < dt * 14) {
                double ox = (Math.random() - 0.5) * kind.size * 0.8, oy = (Math.random() - 0.5) * kind.size * 0.7;
                w.explode(x + ox, y + oy, 1.5 + Math.random() * 1.5, false);
            }
            y += 14 * dt;
            for (Beam b : beams) b.done = true;
            if (deathT > 2.6) alive = false;
            return;
        }
        if (entering) {
            double p = Math.min(1, t / 3.2);
            y = Ease.lerp(-220, homeY, Ease.outCubic(p));
            if (p >= 1) entering = false;
            return;
        }
        invuln = Math.max(0, invuln - dt);
        moveT += dt;
        if (!(kind == BossKind.HIVE_QUEEN && chargeState > 0)) {
            double amp = 230 + phase * 40;
            x = GameConfig.WIDTH / 2.0 + Math.sin(moveT * (0.42 + phase * 0.08)) * amp;
            y = homeY + Math.sin(moveT * 0.9) * 12;
        }
        // phase transitions
        int want = hp / maxHp > 0.66 ? 0 : (hp / maxHp > 0.33 ? 1 : 2);
        if (want > phase) {
            phase = want;
            invuln = 1.4;
            attack = 0;
            attackT = 0;
            pauseT = 1.4;
            for (Beam b : beams) b.done = true;
            chargeState = 0;
            w.bossPhaseChange(this);
            if (kind == BossKind.OMEGA && phase == 1 && !nodesRespawned) {
                nodesRespawned = true;
                spawnNodes(2, nodes.isEmpty() ? 1 : nodes.get(0).maxHp / 1600);
            }
        }
        // Omega's drones
        if (kind == BossKind.OMEGA) updateNodes(dt, w);
        // Singularity's constant gravity
        if (kind == BossKind.SINGULARITY) {
            double strength = (90 + phase * 45) * (phase == 2 && Math.sin(moveT * 0.7) < -0.3 ? -0.8 : 1);
            w.gravity(rx(0), ry(54), strength, dt);
        }
        if (pauseT > 0) {
            pauseT -= dt;
            return;
        }
        attackT += dt;
        int[] seq = sequence();
        int a = seq[attack % seq.length];
        double dur = runAttack(a, dt, w);
        if (attackT >= dur) {
            attack++;
            attackT = 0;
            fireT = fireT2 = 0;
            pauseT = 0.9 - phase * 0.2;
        }
    }

    private void updateNodes(double dt, World w) {
        int i = 0;
        for (Node n : nodes) {
            if (!n.alive) continue;
            n.angle += dt * (0.55 + phase * 0.2);
            double r = 150;
            n.x = x + Math.cos(n.angle) * r;
            n.y = y + Math.sin(n.angle) * r * 0.55 + 10;
            n.flash = Math.max(0, n.flash - dt * 8);
            n.fireT -= dt;
            if (n.fireT <= 0) {
                n.fireT = w.fireInterval(1.7);
                w.fireEnemyAimed(n.x, n.y, 200, BulletArt.ORB_PINK, dmg(11), 0);
            }
            i++;
        }
    }

    /** Base damage; the world applies difficulty scaling when the projectile or beam is created. */
    private double dmg(double base) { return base; }

    // attack ids
    private static final int TURRETS = 0, PROW_FAN = 1, BROADSIDE = 2, RING = 3,
        BROOD = 10, SPIRAL = 11, CHARGE = 12, ACID = 13,
        LANCES = 20, COILS = 21, STORM = 22, SWEEP = 23,
        GAP_RINGS = 30, NEEDLES = 31, CURVE_SPIRAL = 32,
        EYE_BEAM = 40, PINK_RINGS = 41, WING_FANS = 42, OMEGA_SPIRAL = 43;

    private int[] sequence() {
        return switch (kind) {
            case IRONCLAD -> switch (phase) {
                case 0 -> new int[] { TURRETS, PROW_FAN };
                case 1 -> new int[] { TURRETS, BROADSIDE, PROW_FAN };
                default -> new int[] { RING, BROADSIDE, TURRETS, PROW_FAN };
            };
            case HIVE_QUEEN -> switch (phase) {
                case 0 -> new int[] { BROOD, SPIRAL };
                case 1 -> new int[] { SPIRAL, CHARGE, BROOD, ACID };
                default -> new int[] { SPIRAL, CHARGE, ACID, BROOD, CHARGE };
            };
            case STORMCALLER -> switch (phase) {
                case 0 -> new int[] { LANCES, COILS };
                case 1 -> new int[] { LANCES, STORM, COILS };
                default -> new int[] { SWEEP, STORM, COILS, LANCES };
            };
            case SINGULARITY -> switch (phase) {
                case 0 -> new int[] { GAP_RINGS, NEEDLES };
                case 1 -> new int[] { GAP_RINGS, NEEDLES, CURVE_SPIRAL };
                default -> new int[] { CURVE_SPIRAL, GAP_RINGS, NEEDLES };
            };
            case OMEGA -> switch (phase) {
                case 0 -> new int[] { PINK_RINGS, EYE_BEAM, WING_FANS };
                case 1 -> new int[] { EYE_BEAM, WING_FANS, PINK_RINGS, STORM };
                default -> new int[] { OMEGA_SPIRAL, EYE_BEAM, WING_FANS, STORM, PINK_RINGS };
            };
        };
    }

    /** Runs one attack for this tick; returns its total duration. */
    private double runAttack(int a, double dt, World w) {
        fireT -= dt;
        fireT2 -= dt;
        double speedUp = 1 + phase * 0.18;
        switch (a) {
            case TURRETS -> {
                if (fireT <= 0) {
                    fireT = 0.5 / speedUp;
                    boolean left = ((int) (attackT / 0.5)) % 2 == 0;
                    double tx = rx(left ? -30 : 30), ty = ry(-6);
                    for (int i = 0; i < 3; i++) w.fireEnemyAimed(tx, ty + 30, 280 + i * 30, BulletArt.NEEDLE, dmg(10), 0);
                    SoundManager.playAt(Sfx.ENEMY_SHOT, tx);
                }
                return 4.2;
            }
            case PROW_FAN -> {
                if (fireT <= 0) {
                    fireT = 0.85 / speedUp;
                    int n = 9 + phase * 2;
                    double spread = Math.toRadians(80);
                    double off = Math.sin(attackT * 2) * 0.15;
                    for (int i = 0; i < n; i++) {
                        double ang = Math.PI / 2 - spread / 2 + spread * i / (n - 1) + off;
                        w.fireEnemy(rx(0), ry(128), ang, 220, BulletArt.ORB, dmg(11));
                    }
                    SoundManager.playAt(Sfx.ENEMY_SHOT_HEAVY, x);
                }
                return 3.6;
            }
            case BROADSIDE -> {
                if (fireT <= 0) {
                    fireT = 0.11;
                    for (int s = -1; s <= 1; s += 2) {
                        double ang = Math.PI / 2 + s * 0.25 * Math.sin(attackT * 1.5);
                        w.fireEnemy(rx(s * 100), ry(40), ang, 300, BulletArt.NEEDLE, dmg(8));
                    }
                }
                return 3.8;
            }
            case RING -> {
                if (fireT <= 0) {
                    fireT = 0.42;
                    spin += 0.18;
                    for (int i = 0; i < 18; i++) w.fireEnemy(rx(0), ry(20), spin + i * Math.PI * 2 / 18, 170, BulletArt.ORB_BIG, dmg(12));
                    SoundManager.playAt(Sfx.ENEMY_SHOT_HEAVY, x);
                }
                return 4.0;
            }
            case BROOD -> {
                if (fireT <= 0) {
                    fireT = 0.7;
                    for (int s = -1; s <= 1; s += 2) w.launchScout(rx(s * 40), ry(-40), s * 260, 60);
                    SoundManager.playAt(Sfx.SPAWN, x);
                }
                return 2.8;
            }
            case SPIRAL -> {
                if (fireT <= 0) {
                    fireT = 0.085;
                    spin += 0.2 + phase * 0.03;
                    int arms = 2 + phase;
                    for (int i = 0; i < arms; i++) w.fireEnemy(rx(0), ry(110), spin + i * Math.PI * 2 / arms, 190, BulletArt.ORB_PINK, dmg(9));
                }
                return 5.0;
            }
            case CHARGE -> {
                if (chargeState == 0) {
                    chargeState = 1;
                    chargeX = w.player.x;
                    SoundManager.play(Sfx.WARNING, 0, 0.5, 1.4);
                }
                if (chargeState == 1) { // telegraph: shake in place
                    x += (Math.random() - 0.5) * 6;
                    if (attackT > 0.9) chargeState = 2;
                } else if (chargeState == 2) { // dive
                    x = Ease.approach(x, chargeX, 6, dt);
                    y = Ease.approach(y, GameConfig.HEIGHT - 170, 4.5, dt);
                    if (attackT > 1.8) chargeState = 3;
                } else { // return
                    y = Ease.approach(y, homeY, 3, dt);
                    if (attackT > 3.0) { chargeState = 0; return 0; }
                }
                return 3.2;
            }
            case ACID -> {
                if (fireT <= 0) {
                    fireT = 0.09 / speedUp;
                    double ax = 40 + Math.random() * (GameConfig.WIDTH - 80);
                    w.fireEnemy(ax, -10, Math.PI / 2, 150 + Math.random() * 90, BulletArt.ORB_PINK, dmg(9));
                }
                return 4.0;
            }
            case LANCES -> {
                if (beams.isEmpty() && attackT < 0.2) {
                    for (int s = -1; s <= 1; s += 2) beams.add(w.addBeam(rx(s * 36), ry(120), Math.PI / 2, 16, 1.0, 1.7, dmg(60), new Color(90, 200, 255)));
                }
                int s = -1;
                for (Beam b : beams) {
                    b.x = rx(s * 36);
                    b.y = ry(120);
                    double target = Math.atan2(w.player.y - b.y, w.player.x - b.x);
                    if (b.charging()) b.angle = Ease.approach(b.angle, target, 1.2, dt);
                    else b.angle = Ease.approach(b.angle, target, 0.35, dt);
                    s = 1;
                }
                return 3.0;
            }
            case COILS -> {
                if (fireT <= 0) {
                    fireT = 0.5 / speedUp;
                    for (int s = -1; s <= 1; s += 2) {
                        for (int k = -1; k <= 1; k++) w.fireEnemyAimed(rx(s * 100), ry(-30), 230, BulletArt.ORB_BLUE, dmg(10), k * 0.14);
                    }
                    SoundManager.playAt(Sfx.ENEMY_SHOT, x);
                }
                return 3.6;
            }
            case STORM -> {
                if (fireT <= 0) {
                    fireT = 0.75 / speedUp;
                    w.addStrike(w.player.x + (Math.random() - 0.5) * 60, 90);
                    if (phase >= 1) w.addStrike(60 + Math.random() * (GameConfig.WIDTH - 120), 90);
                }
                return 4.0;
            }
            case SWEEP -> {
                if (beams.isEmpty() && attackT < 0.2) {
                    for (int s = -1; s <= 1; s += 2) beams.add(w.addBeam(rx(s * 36), ry(120), Math.PI / 2 + s * 0.9, 18, 1.1, 3.4, dmg(60), new Color(90, 200, 255)));
                }
                int s = -1;
                for (Beam b : beams) {
                    b.x = rx(s * 36);
                    b.y = ry(120);
                    if (!b.charging()) b.angle -= s * dt * 0.55;
                    s = 1;
                }
                return 4.8;
            }
            case GAP_RINGS -> {
                if (fireT <= 0) {
                    fireT = 0.8 / speedUp;
                    spin += 0.7 + Math.random();
                    int n = 30;
                    for (int i = 0; i < n; i++) {
                        if (i % n < 4) continue; // the gap you fly through
                        w.fireEnemy(rx(0), ry(54), spin + i * Math.PI * 2 / n, 135, BulletArt.ORB_VIOLET, dmg(11));
                    }
                    SoundManager.playAt(Sfx.ENEMY_SHOT_HEAVY, x);
                }
                return 5.0;
            }
            case NEEDLES -> {
                if (fireT <= 0) {
                    fireT = 0.6 / speedUp;
                    for (int k = -2; k <= 2; k++) {
                        Bullet b = w.fireEnemyAimed(rx(k * 30), ry(80), 50, BulletArt.NEEDLE, dmg(10), k * 0.08);
                        if (b != null) b.accel = 300;
                    }
                }
                return 4.0;
            }
            case CURVE_SPIRAL -> {
                if (fireT <= 0) {
                    fireT = 0.12;
                    spin += 0.33;
                    for (int i = 0; i < 4; i++) {
                        Bullet b = w.fireEnemy(rx(0), ry(54), spin + i * Math.PI / 2, 150, BulletArt.ORB_VIOLET, dmg(9));
                        if (b != null) b.turnRate = 0.55;
                    }
                }
                return 5.0;
            }
            case EYE_BEAM -> {
                if (beams.isEmpty() && attackT < 0.2) beams.add(w.addBeam(rx(0), ry(160), Math.PI / 2, 22, 1.2, 2.4, dmg(70), new Color(255, 61, 139)));
                for (Beam b : beams) {
                    b.x = rx(0);
                    b.y = ry(160);
                    double target = Math.atan2(w.player.y - b.y, w.player.x - b.x);
                    b.angle = Ease.approach(b.angle, target, b.charging() ? 1.6 : 0.5 + phase * 0.12, dt);
                }
                return 4.0;
            }
            case PINK_RINGS -> {
                if (fireT <= 0) {
                    fireT = 0.85 / speedUp;
                    spin += 0.13;
                    for (int i = 0; i < 16; i++) w.fireEnemy(rx(0), ry(160), spin + i * Math.PI * 2 / 16, 150, BulletArt.ORB_PINK, dmg(11));
                }
                return 4.0;
            }
            case WING_FANS -> {
                if (fireT <= 0) {
                    fireT = 0.7 / speedUp;
                    for (int s = -1; s <= 1; s += 2) {
                        double base = w.angleToPlayer(rx(s * 107), ry(40));
                        for (int k = -2; k <= 2; k++) w.fireEnemy(rx(s * 107), ry(40), base + k * 0.13, 240, BulletArt.NEEDLE, dmg(10));
                    }
                    SoundManager.playAt(Sfx.ENEMY_SHOT_HEAVY, x);
                }
                return 3.6;
            }
            case OMEGA_SPIRAL -> {
                if (fireT <= 0) {
                    fireT = 0.1;
                    spin += 0.27;
                    for (int i = 0; i < 4; i++) {
                        Bullet b = w.fireEnemy(rx(0), ry(160), spin + i * Math.PI / 2, 170, BulletArt.ORB_PINK, dmg(10));
                        if (b != null) b.turnRate = -0.4;
                    }
                }
                return 5.0;
            }
            default -> {
                return 1;
            }
        }
    }

    // ------------------------------------------------------------------ hits

    /** Returns true when the point (with radius) overlaps the boss hull. */
    public boolean hits(double px, double py, double r) {
        double dx = px - x, dy = (py - y) * 1.15;
        double rr = kind.radius + r;
        return dx * dx + dy * dy < rr * rr;
    }

    // ------------------------------------------------------------------ render

    public void render(Graphics2D g, double time) {
        if (!alive) return;
        double shakeX = dying ? (Math.random() - 0.5) * 8 : 0;
        sprite.draw(g, x + shakeX, y, time);
        if (flash > 0) flashSprite.drawAlpha(g, x + shakeX, y, 0, 0, 1, (float) Math.min(0.7, flash));
        if (shielded()) {
            double r = kind.radius + 26 + Math.sin(time * 4) * 3;
            g.setColor(Theme.a(Theme.MAGENTA, 0.08));
            g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            g.setStroke(Draw.stroke(2));
            g.setColor(Theme.a(Theme.MAGENTA, 0.45 + 0.2 * Math.sin(time * 6)));
            g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            for (Node n : nodes) {
                if (!n.alive) continue;
                g.setStroke(Draw.stroke(1.2));
                g.setColor(Theme.a(Theme.MAGENTA, 0.3));
                g.drawLine((int) n.x, (int) n.y, (int) x, (int) y);
            }
        }
        for (Node n : nodes) {
            if (!n.alive) continue;
            Assets.omegaNode().draw(g, n.x, n.y, time + n.id);
            if (n.flash > 0) Assets.omegaNodeFlash().drawAlpha(g, n.x, n.y, 0, 0, 1, (float) Math.min(0.8, n.flash));
            double bw = 50;
            g.setColor(Theme.a(Color.BLACK, 0.6));
            g.fillRect((int) (n.x - bw / 2) - 1, (int) n.y + 38, (int) bw + 2, 5);
            g.setColor(Theme.MAGENTA);
            g.fillRect((int) (n.x - bw / 2), (int) n.y + 39, (int) (bw * n.hp / n.maxHp), 3);
        }
        if (kind == BossKind.HIVE_QUEEN && chargeState == 1) {
            g.setColor(Theme.a(Theme.RED, 0.18 + 0.12 * Math.sin(time * 30)));
            g.fillRect((int) chargeX - 60, (int) y, 120, GameConfig.HEIGHT);
        }
    }
}
