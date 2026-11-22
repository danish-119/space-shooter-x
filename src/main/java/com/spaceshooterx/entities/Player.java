package com.spaceshooterx.entities;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.Ability;
import com.spaceshooterx.data.WeaponType;
import com.spaceshooterx.engine.Action;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.Input;
import com.spaceshooterx.game.Loadout;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.BulletArt;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Sprite;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.Ellipse2D;

/** The player's ship: movement, weapons, shield/hull, power-ups and the special ability. */
public final class Player {
    public static final double HITBOX = 9;      // forgiving shmup-style core hitbox
    public static final double BODY = 26;       // contact radius vs ships and rocks
    public static final int SIZE = 64;

    public final Loadout load;
    public double x = GameConfig.WIDTH / 2.0, y = GameConfig.HEIGHT - 110;
    private double vx, vy;
    public double hull, shield;
    private double shieldDelay;
    public double invuln;
    public int power;
    public int bombs;
    public double rapid, magnetSurge, overdrive, aegis, dash;
    public double abilityCooldown;
    private double fireTimer, missileTimer;
    private double dashDx, dashDy;
    private double bank;
    private double hitFlash, shieldRipple;
    public boolean focus;
    public boolean alive = true;
    public boolean controlsEnabled = true;
    private boolean lowHullWarned;
    private final Sprite sprite, flash;
    private double time;
    private int shotParity;

    public Player(Loadout load) {
        this.load = load;
        this.hull = load.hullMax;
        this.shield = load.shieldMax;
        this.power = load.startPower;
        this.bombs = load.bombs;
        this.sprite = Assets.ship(load.ship, load.skin, SIZE);
        this.flash = Assets.shipFlash(load.ship, SIZE);
    }

    public double hullFrac() { return hull / load.hullMax; }
    public double shieldFrac() { return load.shieldMax <= 0 ? 0 : shield / load.shieldMax; }
    public double abilityReady() { return 1 - abilityCooldown / load.abilityCooldown; }
    public boolean invulnerable() { return invuln > 0 || aegis > 0 || dash > 0; }

    public double magnetRadius() { return magnetSurge > 0 ? 900 : load.magnetRadius; }

    // ------------------------------------------------------------------ update

    public void update(double dt, World w, Input in) {
        time += dt;
        if (!alive) return;
        boolean ctl = controlsEnabled;
        focus = ctl && in.down(Action.FOCUS);
        double speed = load.speed * (focus ? 0.45 : 1);

        double tx = 0, ty = 0;
        if (ctl && w.settings.mouseControl && in.mouseX() >= 0) {
            double dx = in.mouseX() - x, dy = in.mouseY() - y;
            double d = Math.hypot(dx, dy);
            if (d > 4) {
                double s = Math.min(speed, d * 9);
                tx = dx / d * s;
                ty = dy / d * s;
            }
        } else if (ctl) {
            if (in.down(Action.LEFT)) tx -= 1;
            if (in.down(Action.RIGHT)) tx += 1;
            if (in.down(Action.UP)) ty -= 1;
            if (in.down(Action.DOWN)) ty += 1;
            double len = Math.hypot(tx, ty);
            double ax = in.moveX(), ay = in.moveY(), alen = Math.hypot(ax, ay);
            if (alen > 0 && in.usingPad()) {
                // analog stick: speed follows how far the stick is pushed
                tx = ax * speed;
                ty = ay * speed;
            } else if (len > 0) {
                tx = tx / len * speed;
                ty = ty / len * speed;
            }
        }
        if (dash > 0) {
            dash -= dt;
            vx = dashDx;
            vy = dashDy;
            w.particles.engineTrail(x, y, load.skin.glow(load.ship), 1.6);
        } else {
            vx = Ease.approach(vx, tx, 16, dt);
            vy = Ease.approach(vy, ty, 16, dt);
        }
        x = Math.max(28, Math.min(GameConfig.WIDTH - 28, x + vx * dt));
        y = Math.max(40, Math.min(GameConfig.HEIGHT - 34, y + vy * dt));
        bank = Ease.approach(bank, Math.max(-1, Math.min(1, vx / load.speed)), 10, dt);

        // timers
        invuln = Math.max(0, invuln - dt);
        rapid = Math.max(0, rapid - dt);
        magnetSurge = Math.max(0, magnetSurge - dt);
        overdrive = Math.max(0, overdrive - dt);
        aegis = Math.max(0, aegis - dt);
        hitFlash = Math.max(0, hitFlash - dt * 4);
        shieldRipple = Math.max(0, shieldRipple - dt * 3);
        abilityCooldown = Math.max(0, abilityCooldown - dt);

        // shield regeneration after a short delay without damage
        if (shieldDelay > 0) shieldDelay -= dt;
        else if (shield < load.shieldMax) shield = Math.min(load.shieldMax, shield + load.shieldRegen * dt);

        // engine trails
        Color glow = load.skin.glow(load.ship);
        double thrust = 0.6 + Math.max(0, -vy / load.speed) * 0.8;
        w.particles.engineTrail(x - 9, y + 26, glow, thrust);
        w.particles.engineTrail(x + 9, y + 26, glow, thrust);

        // weapons
        boolean wantFire = ctl && (w.settings.autoFire || in.down(Action.FIRE) || (w.settings.mouseControl && in.mouseDown(1)));
        fireTimer -= dt;
        if (wantFire && fireTimer <= 0) {
            fire(w);
            double interval = load.weapon.interval / load.fireRateMul;
            if (rapid > 0) interval *= 0.6;
            if (overdrive > 0) interval *= 0.5;
            fireTimer += interval;
            if (fireTimer < -interval) fireTimer = 0;
        } else if (fireTimer < 0) {
            fireTimer = 0;
        }
        if (load.missileLevel > 0) {
            missileTimer -= dt;
            if (missileTimer <= 0 && w.hasTargets()) {
                fireMissiles(w);
                missileTimer = load.missileLevel >= 3 ? 1.5 : 2.3;
            }
        }

        if (ctl && in.pressed(Action.ABILITY)) useAbility(w);
        if (ctl && in.pressed(Action.BOMB)) useBomb(w);

        if (!lowHullWarned && hullFrac() < 0.3) {
            lowHullWarned = true;
            SoundManager.play(Sfx.LOW_HULL);
        } else if (hullFrac() > 0.45) {
            lowHullWarned = false;
        }
    }

    // ------------------------------------------------------------------ weapons

    private void fire(World w) {
        WeaponType wt = load.weapon;
        double dmg = wt.damage * load.damageMul * (overdrive > 0 ? 1.25 : 1);
        double sp = wt.speed;
        double nx = x, ny = y - 30;
        shotParity++;
        switch (wt) {
            case PULSE -> {
                double[][] lanes = switch (power) {
                    case 1 -> new double[][] { { 0, 0 } };
                    case 2 -> new double[][] { { -7, 0 }, { 7, 0 } };
                    case 3 -> new double[][] { { -13, 0 }, { 0, 0 }, { 13, 0 } };
                    case 4 -> new double[][] { { -19, 0 }, { -6.5, 0 }, { 6.5, 0 }, { 19, 0 } };
                    default -> new double[][] { { -19, 0 }, { -6.5, 0 }, { 6.5, 0 }, { 19, 0 }, { -24, -0.14 }, { 24, 0.14 } };
                };
                for (double[] l : lanes) w.firePlayer(nx + l[0], ny + Math.abs(l[0]) * 0.4, Math.sin(l[1]) * sp, -Math.cos(l[1]) * sp, dmg, 5, BulletArt.PULSE, 0, false);
                SoundManager.playVaried(Sfx.SHOOT_PULSE, x, 0.05);
            }
            case SCATTER -> {
                int n = 1 + power * 2;
                double spread = Math.toRadians(10 + power * 11);
                for (int i = 0; i < n; i++) {
                    double a = -spread / 2 + spread * i / (n - 1.0);
                    w.firePlayer(nx, ny, Math.sin(a) * sp, -Math.cos(a) * sp, dmg, 6, BulletArt.SCATTER, 0, false);
                }
                SoundManager.playVaried(Sfx.SHOOT_SCATTER, x, 0.05);
            }
            case PLASMA -> {
                double size = 8 + power * 1.6;
                int pierce = 1 + power / 2 + (power >= 4 ? 1 : 0);
                if (power >= 5) {
                    w.firePlayer(nx - 10, ny, 0, -sp, dmg * 0.8, size, BulletArt.PLASMA, pierce, false);
                    w.firePlayer(nx + 10, ny, 0, -sp, dmg * 0.8, size, BulletArt.PLASMA, pierce, false);
                } else {
                    w.firePlayer(nx, ny, 0, -sp, dmg * (1 + (power - 1) * 0.18), size, BulletArt.PLASMA, pierce, false);
                }
                if (power >= 3) {
                    for (int s = -1; s <= 1; s += 2) {
                        double a = s * 0.22;
                        w.firePlayer(nx + s * 16, ny + 6, Math.sin(a) * sp * 0.9, -Math.cos(a) * sp * 0.9, dmg * 0.35, 6, BulletArt.PLASMA, 0, false);
                    }
                }
                SoundManager.playVaried(Sfx.SHOOT_PLASMA, x, 0.04);
            }
            case SEEKER -> {
                int n = switch (power) { case 1 -> 1; case 2, 3 -> 2; case 4 -> 3; default -> 4; };
                for (int i = 0; i < n; i++) {
                    double side = (i % 2 == 0 ? -1 : 1) * (1 + i / 2) * (shotParity % 2 == 0 ? 1 : -1);
                    double a = side * 0.45;
                    w.firePlayer(nx + side * 8, ny + 8, Math.sin(a) * sp, -Math.cos(a) * sp, dmg, 6, BulletArt.SEEKER, 0, true);
                }
                SoundManager.playVaried(Sfx.SHOOT_SEEKER, x, 0.08);
            }
        }

    }

    private void fireMissiles(World w) {
        int n = load.missileLevel >= 2 ? 2 : 1;
        for (int i = 0; i < n; i++) {
            double side = i == 0 ? -1 : 1;
            w.firePlayer(x + side * 22, y, side * 200, -260, 28 * load.damageMul, 7, BulletArt.MISSILE, 0, true);
        }
        SoundManager.playAt(Sfx.MISSILE, x);
    }

    // ------------------------------------------------------------------ ability and bomb

    private void useAbility(World w) {
        if (abilityCooldown > 0) {
            SoundManager.play(Sfx.UI_ERROR, 0, 0.5, 1);
            return;
        }
        Ability a = load.ship.ability;
        abilityCooldown = load.abilityCooldown;
        w.stats.abilities++;
        Color c = load.skin.glow(load.ship);
        switch (a) {
            case OVERDRIVE -> {
                overdrive = a.duration;
                SoundManager.play(Sfx.OVERDRIVE);
                w.particles.shockwave(x, y, 90, c, 0.5);
                w.banner("OVERDRIVE", c);
            }
            case PHASE_DASH -> {
                double dx = vx, dy = vy;
                double len = Math.hypot(dx, dy);
                if (len < 30) { dx = 0; dy = -1; len = 1; }
                double dashSpeed = 1500;
                dashDx = dx / len * dashSpeed;
                dashDy = dy / len * dashSpeed;
                dash = a.duration * 0.6;
                invuln = Math.max(invuln, a.duration);
                SoundManager.play(Sfx.DASH);
                w.particles.implode(x, y, c, 60, 14);
            }
            case AEGIS -> {
                shield = load.shieldMax;
                aegis = a.duration;
                SoundManager.play(Sfx.ABILITY);
                w.particles.shockwave(x, y, 120, Theme.GREEN, 0.6);
                w.banner("AEGIS", Theme.GREEN);
            }
            case CHRONO -> {
                w.startChrono(a.duration);
                SoundManager.play(Sfx.CHRONO);
                w.particles.shockwave(x, y, 900, Theme.MAGENTA, 1.0);
                w.banner("CHRONO FIELD", Theme.MAGENTA);
            }
            case EMP -> {
                w.emp(a.duration);
                SoundManager.play(Sfx.EMP);
                w.particles.shockwave(x, y, 1000, Theme.BLUE, 0.8);
                w.banner("EMP", Theme.BLUE);
            }
            case NOVA_BURST -> {
                w.areaDamage(x, y, 260, 260 * load.damageMul, true);
                invuln = Math.max(invuln, 0.5);
                SoundManager.play(Sfx.NOVA);
                w.particles.shockwave(x, y, 260, Theme.ORANGE, 0.55);
                w.particles.explosion(x, y, 4, Theme.ORANGE, Theme.AMBER);
                w.fx.shake(0.5);
                w.fx.flash(new Color(255, 200, 120), 0.35);
            }
        }
    }

    private void useBomb(World w) {
        if (bombs <= 0) {
            SoundManager.play(Sfx.UI_ERROR, 0, 0.5, 1);
            return;
        }
        bombs--;
        w.stats.bombsUsed++;
        invuln = Math.max(invuln, 1.2);
        w.bomb(x, y);
    }

    // ------------------------------------------------------------------ damage and pickups

    /** Applies damage. Returns true when the ship was destroyed. */
    public boolean damage(double amount, World w) {
        if (!alive || invulnerable()) return false;
        shieldDelay = 2.6;
        if (shield > 0) {
            double absorbed = Math.min(shield, amount);
            shield -= absorbed;
            amount -= absorbed;
            if (shield <= 0) {
                SoundManager.play(Sfx.SHIELD_DOWN);
                w.particles.shockwave(x, y, 60, Theme.BLUE, 0.4);
            } else {
                SoundManager.playVaried(Sfx.SHIELD_HIT, x, 0.06);
            }
            shieldRipple = 1;
            invuln = 0.35;
        }
        if (amount > 0) {
            hull -= amount;
            w.stats.hullDamage += amount;
            hitFlash = 1;
            invuln = 1.0;
            if (power > load.startPower) power--; // losing power on hull hits keeps runs tense
            SoundManager.play(Sfx.PLAYER_HIT);
            w.fx.shake(0.45);
            w.fx.flash(new Color(255, 50, 60), 0.25);
            w.particles.explosion(x, y, 0.8, new Color(255, 120, 80), Color.WHITE);
        }
        if (hull <= 0) {
            hull = 0;
            alive = false;
            return true;
        }
        return false;
    }

    public void heal(double amount) { hull = Math.min(load.hullMax, hull + amount); }

    public void restoreShield() { shield = load.shieldMax; shieldDelay = 0; }

    // ------------------------------------------------------------------ render

    public void render(Graphics2D g, World w) {
        if (!alive) return;
        boolean blink = invuln > 0 && aegis <= 0 && dash <= 0 && ((int) (time * 18) % 2 == 0);
        double squash = 1 - Math.abs(bank) * 0.12;
        float alpha = blink ? 0.35f : (dash > 0 ? 0.55f : 1f);
        // squash horizontally when banking
        java.awt.geom.AffineTransform saved = g.getTransform();
        g.translate(x, y);
        g.scale(squash, 1);
        sprite.drawAlpha(g, 0, 0, 0, 0, 1, alpha);
        if (hitFlash > 0) flash.drawAlpha(g, 0, 0, 0, 0, 1, (float) (hitFlash * 0.8));
        g.setTransform(saved);

        // shield bubble
        double sf = shieldFrac();
        if (sf > 0.02 || aegis > 0) {
            double r = 40 + Math.sin(time * 4) * 1.5;
            Color c = aegis > 0 ? Theme.GREEN : Theme.BLUE;
            g.setStroke(Draw.stroke(aegis > 0 ? 3 : 1.5));
            g.setColor(Theme.a(c, aegis > 0 ? 0.6 + 0.3 * Math.sin(time * 20) : 0.12 + sf * 0.25));
            g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            g.setColor(Theme.a(c, aegis > 0 ? 0.12 : 0.04 + sf * 0.05));
            g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        if (shieldRipple > 0.02) {
            double r = 40 + (1 - shieldRipple) * 26;
            g.setStroke(Draw.stroke(2.5));
            g.setColor(Theme.a(new Color(140, 210, 255), shieldRipple));
            g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        if (overdrive > 0) {
            double r = 34 + Math.sin(time * 30) * 3;
            g.setStroke(Draw.stroke(2));
            g.setColor(Theme.a(load.skin.glow(load.ship), 0.5));
            g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        // precision-mode hitbox indicator
        if (focus) {
            g.setColor(Theme.a(Color.WHITE, 0.9));
            g.fill(new Ellipse2D.Double(x - 4, y - 4, 8, 8));
            g.setStroke(Draw.stroke(1.5));
            g.setColor(Theme.a(Theme.MAGENTA, 0.9));
            g.draw(new Ellipse2D.Double(x - HITBOX, y - HITBOX, HITBOX * 2, HITBOX * 2));
        }
    }
}
