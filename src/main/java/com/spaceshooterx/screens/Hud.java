package com.spaceshooterx.screens;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.engine.Action;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.entities.Boss;
import com.spaceshooterx.entities.Player;
import com.spaceshooterx.game.RunResult;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Settings;

import java.awt.*;
import java.awt.geom.Rectangle2D;

/** Heads-up display: score, combo, mission progress, boss health, hull/shield, weapon, bombs, ability, banners. */
public final class Hud {
    private static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;
    private final World w;
    private final Settings settings;
    private double shownScore, shownHull = 1, shownShield = 1, shownBoss = 1, lagHull = 1, lagBoss = 1;
    private double t;
    // "juice": short animation impulses triggered by state changes
    private double scorePunch, multPunch, hullShake, shieldFlash, powerPop, powerLoss, bombPop, creditPop, readyBurst;
    private long prevScore;
    private int prevMult = 1, prevPower = -1, prevBombs = -1, prevCredits;
    private double prevHull = -1, prevShield = -1;
    private boolean wasReady = true;

    /** Keycap label for an action: controller button while a pad is in use, else the bound key. */
    private static String prompt(Action a) {
        return com.spaceshooterx.engine.GameApp.get().input().prompt(a);
    }

    public Hud(World w, Settings settings) {
        this.w = w;
        this.settings = settings;
    }

    public void update(double dt) {
        t += dt;
        shownScore = Ease.approach(shownScore, w.stats.score, 10, dt);
        if (Math.abs(shownScore - w.stats.score) < 1) shownScore = w.stats.score;
        Player p = w.player;
        shownHull = Ease.approach(shownHull, p.hullFrac(), 14, dt);
        lagHull = p.hullFrac() > lagHull ? p.hullFrac() : Ease.approach(lagHull, p.hullFrac(), 2.2, dt);
        shownShield = Ease.approach(shownShield, p.shieldFrac(), 14, dt);
        if (w.boss != null) {
            shownBoss = Ease.approach(shownBoss, w.boss.hpFrac(), 8, dt);
            lagBoss = w.boss.hpFrac() > lagBoss ? w.boss.hpFrac() : Ease.approach(lagBoss, w.boss.hpFrac(), 1.6, dt);
        } else {
            shownBoss = lagBoss = 1;
        }
        // detect changes and kick the matching animation
        if (w.stats.score > prevScore) scorePunch = Math.min(1, scorePunch + (w.stats.score - prevScore >= 300 ? 0.7 : 0.25));
        if (w.multiplier > prevMult) multPunch = 1;
        if (prevHull >= 0 && p.hull < prevHull - 0.5) hullShake = 1;
        if (prevShield >= 0 && p.shield < prevShield - 0.5) shieldFlash = 1;
        if (prevPower >= 0 && p.power > prevPower) powerPop = 1;
        if (prevPower >= 0 && p.power < prevPower) powerLoss = 1;
        if (prevBombs >= 0 && p.bombs != prevBombs) bombPop = 1;
        if (w.stats.credits > prevCredits) creditPop = Math.min(1, creditPop + 0.35);
        boolean ready = p.abilityReady() >= 1;
        if (ready && !wasReady) readyBurst = 1;
        wasReady = ready;
        prevScore = w.stats.score; prevMult = w.multiplier; prevHull = p.hull; prevShield = p.shield;
        prevPower = p.power; prevBombs = p.bombs; prevCredits = w.stats.credits;
        double k = Math.exp(-dt * 5);
        scorePunch *= k; multPunch *= Math.exp(-dt * 3.5); hullShake *= Math.exp(-dt * 4); shieldFlash *= k;
        powerPop *= Math.exp(-dt * 3); powerLoss *= Math.exp(-dt * 3); bombPop *= k; creditPop *= k;
        readyBurst = Math.max(0, readyBurst - dt * 0.9);
    }

    public void render(Graphics2D g, double alpha) {
        Composite saved = g.getComposite();
        // panels slide in from the screen edges at the start of a mission
        double slide = 1 - Ease.outBack(Math.min(1, t / 0.9));
        if (alpha < 1) g.setComposite(Sprite.Alpha.get(alpha));
        Player p = w.player;
        // low hull vignette
        if (p.alive && p.hullFrac() < 0.3) {
            double pulse = 0.45 + 0.25 * Math.sin(t * 6);
            g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(W / 2.0, H / 2.0), W * 0.7f, new float[] { 0.55f, 1f },
                new Color[] { new Color(0, 0, 0, 0), Theme.a(Theme.RED, pulse * (settings.reduceFlashes ? 0.4 : 1)) }));
            g.fill(new Rectangle2D.Double(0, 0, W, H));
        }
        if (w.chronoActive()) {
            g.setColor(Theme.a(new Color(140, 60, 220), 0.12));
            g.fillRect(0, 0, W, H);
        }
        g.translate(0, -slide * 110);
        score(g);
        center(g);
        runCredits(g);
        g.translate(0, slide * 220);
        hull(g, p);
        loadout(g, p);
        g.translate(0, -slide * 110);
        banners(g);
        if (w.state == World.State.BOSS_WARNING) bossWarning(g);
        g.setComposite(saved);
    }

    private void score(Graphics2D g) {
        double x = 16, y = 14;
        Draw.panel(g, x, y, 290, 66, null, 0.85);
        Draw.text(g, "SCORE", Theme.bold(11), Theme.TEXT_3, x + 16, y + 20, Draw.LEFT);
        java.awt.geom.AffineTransform at = g.getTransform();
        double sc = 1 + scorePunch * 0.12;
        g.translate(x + 16, y + 44);
        g.scale(sc, sc);
        Draw.text(g, String.format("%,d", Math.round(shownScore)), Theme.display(26), Images.mix(Theme.TEXT, Theme.CYAN, scorePunch), 0, 8, Draw.LEFT);
        g.setTransform(at);
        // multiplier badge with chain timer ring
        double cx = x + 250, cy = y + 33;
        if (multPunch > 0.02) {
            double rr = 22 + (1 - multPunch) * 30;
            g.setStroke(Draw.stroke(3));
            g.setColor(Theme.a(Theme.MAGENTA, multPunch));
            g.drawOval((int) (cx - rr), (int) (cy - rr), (int) (rr * 2), (int) (rr * 2));
            g.setColor(Theme.a(Theme.MAGENTA, 0.25 * multPunch));
            g.fillOval((int) cx - 24, (int) cy - 24, 48, 48);
        }
        if (w.multiplier > 1 || w.chain > 0) {
            Draw.ring(g, cx, cy, 22, w.chainTimer / 2.6, Theme.MAGENTA, 3.5);
            Draw.textMid(g, "x" + w.multiplier, Theme.display((float) (17 + multPunch * 9)), w.multiplier > 1 ? Theme.MAGENTA : Theme.TEXT_2, cx, cy, Draw.CENTER);
            Draw.text(g, w.chain + " CHAIN", Theme.bold(10), Theme.TEXT_3, cx, cy + 36, Draw.CENTER);
        } else {
            Draw.ring(g, cx, cy, 22, 0, Theme.MAGENTA, 3);
            Draw.textMid(g, "x1", Theme.display(16), Theme.TEXT_3, cx, cy, Draw.CENTER);
        }
    }

    private void center(Graphics2D g) {
        Boss b = w.boss;
        if (b != null) {
            double bw = 600, x = (W - bw) / 2, y = 22;
            double appear = Ease.outCubic(b.t / 1.5);
            Composite c = g.getComposite();
            g.setComposite(Sprite.Alpha.get(appear * (b.dying ? Math.max(0, 1 - b.deathT) : 1)));
            Draw.text(g, b.kind.title.toUpperCase(), Theme.display(18), Theme.TEXT, x, y + 12, Draw.LEFT);
            Draw.text(g, b.kind.subtitle, Theme.semi(14), Theme.TEXT_3, x + bw, y + 12, Draw.RIGHT);
            Color col = b.shielded() ? Theme.MAGENTA : (b.phase == 2 ? Theme.RED : (b.phase == 1 ? Theme.ORANGE : Theme.AMBER));
            g.setColor(Theme.a(Color.BLACK, 0.55));
            g.fill(Draw.chamfer(x - 2, y + 20, bw + 4, 18, 6));
            double frac = b.entering() ? Ease.outCubic(b.t / 3.2) : shownBoss;
            if (!b.entering()) {
                g.setColor(Theme.a(Color.WHITE, 0.6));
                g.fill(Draw.chamfer(x, y + 22, bw * lagBoss, 14, 5));
            }
            g.setPaint(new GradientPaint((float) x, 0, col.darker(), (float) (x + bw), 0, col));
            g.fill(Draw.chamfer(x, y + 22, bw * frac, 14, 5));
            g.setColor(Theme.a(Color.WHITE, 0.3));
            g.fillRect((int) x + 2, (int) y + 23, (int) Math.max(0, bw * frac - 6), 3);
            for (double notch : new double[] { 0.66, 0.33 }) {
                g.setColor(Theme.a(Color.WHITE, 0.7));
                g.fillRect((int) (x + bw * notch), (int) y + 20, 2, 18);
            }
            if (b.shielded()) Draw.text(g, "SHIELDED  ·  DESTROY THE DRONES", Theme.bold(13), Theme.MAGENTA, W / 2.0, y + 56, Draw.CENTER);
            g.setComposite(c);
            return;
        }
        double y = 30;
        if (w.mode == World.Mode.CAMPAIGN) {
            Draw.spaced(g, w.stage.code() + "  ·  " + w.stage.name.toUpperCase(), Theme.bold(14), Theme.TEXT_2, W / 2.0, y, 2, Draw.CENTER);
            int total = Math.max(1, w.director.wavesTotal());
            double frac = Math.min(1, w.director.waveIndex() / (double) total);
            Draw.bar(g, W / 2.0 - 110, y + 10, 220, 5, frac, w.currentSector().color, null);
            boolean met = RunResult.objectiveMet(w);
            String obj = w.stage.objectiveText() + "   " + RunResult.objectiveProgress(w);
            Assets.drawIcon(g, met ? "star" : "star_empty", W / 2.0 - Draw.width(g, obj, Theme.semi(13)) / 2 - 20, y + 22, 14, met ? Theme.AMBER : Theme.TEXT_3);
            Draw.text(g, obj, Theme.semi(13), met ? Theme.AMBER : Theme.TEXT_3, W / 2.0, y + 34, Draw.CENTER);
        } else {
            Draw.text(g, "WAVE " + Math.max(1, w.stats.wave), Theme.display(20), Theme.MAGENTA, W / 2.0, y + 6, Draw.CENTER);
            Draw.spaced(g, w.currentSector().title.toUpperCase(), Theme.bold(12), Theme.TEXT_3, W / 2.0, y + 26, 2, Draw.CENTER);
        }
    }

    private void runCredits(Graphics2D g) {
        double x = W - 16 - 200, y = 14;
        Draw.panel(g, x, y, 200, 66, null, 0.85);
        Draw.text(g, "CREDITS", Theme.bold(11), Theme.TEXT_3, x + 16, y + 20, Draw.LEFT);
        Draw.credits(g, w.stats.credits, x + 16, y + 44, (float) (22 + creditPop * 5), Draw.LEFT, Images.mix(Theme.AMBER, Color.WHITE, creditPop * 0.6));
        Draw.keycap(g, prompt(Action.PAUSE), x + 152, y + 22, 20);
        Assets.drawIcon(g, "pause", x + 170, y + 38, 18, Theme.TEXT_3);
    }

    private void hull(Graphics2D g, Player p) {
        double x = 16 + Math.sin(t * 70) * 7 * hullShake, y = H - 84, pw = 330;
        Draw.panel(g, x, y, pw, 70, hullShake > 0.1 ? Theme.RED : null, 0.85);
        if (hullShake > 0.02) {
            g.setColor(Theme.a(Theme.RED, 0.25 * hullShake));
            g.fill(Draw.chamfer(x, y, pw, 70, 12));
        }
        if (shieldFlash > 0.02) {
            g.setColor(Theme.a(Theme.BLUE, 0.35 * shieldFlash));
            g.fillRect((int) x + 38, (int) y + 12, (int) pw - 106, 17);
        }
        // shield
        Assets.drawIcon(g, "shield", x + 14, y + 12, 18, Theme.BLUE);
        Draw.bar(g, x + 40, y + 16, pw - 110, 9, shownShield, Theme.BLUE, new Color(30, 90, 200));
        Draw.text(g, String.valueOf(Math.round(p.shield)), Theme.bold(15), Theme.BLUE, x + pw - 16, y + 26, Draw.RIGHT);
        // hull with a lagging "damage taken" segment
        double hf = shownHull;
        Color hc = hf > 0.5 ? Theme.GREEN : (hf > 0.25 ? Theme.AMBER : Theme.RED);
        Assets.drawIcon(g, "hull", x + 12, y + 38, 22, hc);
        double bx = x + 40, bw = pw - 110, by = y + 40, bh = 14;
        g.setColor(Theme.a(Color.BLACK, 0.45));
        g.fill(Draw.chamfer(bx, by, bw, bh, 4));
        g.setColor(Theme.a(Color.WHITE, 0.55));
        g.fill(Draw.chamfer(bx, by, bw * lagHull, bh, 4));
        g.setPaint(new GradientPaint((float) bx, 0, hc.darker(), (float) (bx + bw), 0, hc));
        g.fill(Draw.chamfer(bx, by, bw * hf, bh, 4));
        for (int i = 1; i < 10; i++) {
            g.setColor(Theme.a(Color.BLACK, 0.35));
            g.fillRect((int) (bx + bw * i / 10.0), (int) by, 1, (int) bh);
        }
        Draw.text(g, String.valueOf((int) Math.ceil(p.hull)), Theme.bold(20), hc, x + pw - 16, y + 54, Draw.RIGHT);
    }

    private void loadout(Graphics2D g, Player p) {
        double pw = 390, x = W - 16 - pw, y = H - 84;
        Draw.panel(g, x, y, pw, 70, null, 0.85);
        // weapon + power
        var wt = p.load.weapon;
        g.setColor(Theme.a(wt.color, 0.14));
        g.fillOval((int) x + 12, (int) y + 13, 44, 44);
        Assets.drawIcon(g, wt.icon, x + 22, y + 23, 24, wt.color);
        Draw.text(g, wt.title.toUpperCase(), Theme.bold(14), Theme.TEXT, x + 66, y + 30, Draw.LEFT);
        Draw.pips(g, x + 66, y + 40, 5, p.power, 8, powerLoss > 0.05 ? Images.mix(Theme.VIOLET, Theme.RED, powerLoss) : (p.power >= 5 ? Theme.MAGENTA : Theme.VIOLET));
        if (powerPop > 0.02) {
            double px = x + 66 + (p.power - 1) * (8 * 1.9 + 3) + 7.6;
            double rr = 6 + (1 - powerPop) * 16;
            g.setStroke(Draw.stroke(2));
            g.setColor(Theme.a(Theme.VIOLET, powerPop));
            g.drawOval((int) (px - rr), (int) (y + 44 - rr), (int) (rr * 2), (int) (rr * 2));
        }
        // bombs
        double bx = x + 200;
        Draw.text(g, "BOMBS", Theme.bold(10), Theme.TEXT_3, bx, y + 22, Draw.LEFT);
        for (int i = 0; i < Math.min(5, p.bombs); i++) {
            int bs = (int) Math.round(18 + (i == Math.min(5, p.bombs) - 1 ? bombPop * 8 : 0));
            Assets.drawIcon(g, "bomb", bx + i * 18 - (bs - 18) / 2.0, y + 30 - (bs - 18) / 2.0, bs, Theme.ORANGE);
        }
        if (p.bombs > 5) Draw.text(g, "+" + (p.bombs - 5), Theme.bold(13), Theme.ORANGE, bx + 92, y + 44, Draw.LEFT);
        if (p.bombs == 0) Draw.text(g, "EMPTY", Theme.bold(13), Theme.TEXT_3, bx, y + 44, Draw.LEFT);
        Draw.keycap(g, prompt(Action.BOMB), bx, y + 58, 16);
        // ability ring
        double cx = x + pw - 44, cy = y + 35;
        double ready = p.abilityReady();
        boolean ok = ready >= 1;
        if (ok) {
            double pulse = 0.5 + 0.5 * Math.sin(t * 5);
            g.setColor(Theme.a(Theme.MAGENTA, 0.15 + 0.15 * pulse));
            g.fillOval((int) cx - 30, (int) cy - 30, 60, 60);
        }
        Draw.ring(g, cx, cy, 24, ready, ok ? Theme.MAGENTA : Theme.a(Theme.MAGENTA, 0.6), 4);
        if (readyBurst > 0.02) {
            double rr = 24 + (1 - readyBurst) * 40;
            g.setStroke(Draw.stroke(3));
            g.setColor(Theme.a(Theme.MAGENTA, readyBurst));
            g.drawOval((int) (cx - rr), (int) (cy - rr), (int) (rr * 2), (int) (rr * 2));
            Draw.text(g, "READY", Theme.bold(14), Theme.a(Theme.MAGENTA, Math.min(1, readyBurst * 2)), cx, y - 8 - (1 - readyBurst) * 10, Draw.CENTER);
        }
        Assets.drawIcon(g, p.load.ship.ability.icon, cx - 13, cy - 13, 26, ok ? Color.WHITE : Theme.TEXT_3);
        Draw.keycap(g, prompt(Action.ABILITY), cx - 62, cy + 18, 16);
        if (!ok) Draw.text(g, String.valueOf((int) Math.ceil(p.abilityCooldown)), Theme.bold(13), Theme.TEXT_2, cx - 46, cy - 8, Draw.RIGHT);
        // timed effects above the panel
        double ex = x;
        ex = effect(g, "firerate", "RAPID", p.rapid, 8, Theme.AMBER, ex, y - 30);
        ex = effect(g, "magnet", "TRACTOR", p.magnetSurge, 8, Theme.MAGENTA, ex, y - 30);
        ex = effect(g, "ab_overdrive", "OVERDRIVE", p.overdrive, 5, Theme.CYAN, ex, y - 30);
        effect(g, "ab_aegis", "AEGIS", p.aegis, 3, Theme.GREEN, ex, y - 30);
    }

    private double effect(Graphics2D g, String icon, String label, double left, double max, Color c, double x, double y) {
        if (left <= 0) return x;
        double w = 112;
        Draw.panel(g, x, y, w, 24, null, 0.85);
        Assets.drawIcon(g, icon, x + 6, y + 4, 16, c);
        Draw.text(g, label, Theme.bold(11), c, x + 26, y + 16, Draw.LEFT);
        g.setColor(c);
        g.fillRect((int) x + 2, (int) y + 21, (int) ((w - 4) * Math.min(1, left / max)), 2);
        return x + w + 6;
    }

    private void banners(Graphics2D g) {
        int i = 0;
        for (World.Banner b : w.banners) {
            double age = w.time - b.start();
            double in = Ease.outBack(Math.min(1, age / 0.35)), out = age > 2.6 ? Ease.inCubic((age - 2.6) / 0.6) : 0;
            double a = Math.max(0, Math.min(1, age / 0.2) - out);
            double y = 230 + i * 92 - out * 30;
            Sprite title = Draw.glowText(b.title(), Theme.display(38), Color.WHITE, b.color(), 12);
            Composite c = g.getComposite();
            g.setComposite(Sprite.Alpha.get(a));
            // stripe behind the banner
            double sw = (title.w + 160) * in;
            g.setPaint(new GradientPaint((float) (W / 2.0 - sw / 2), 0, Theme.a(b.color(), 0), (float) (W / 2.0), 0, Theme.a(b.color(), 0.18), true));
            g.fill(new Rectangle2D.Double(W / 2.0 - sw / 2, y - 34, sw, 74));
            title.draw(g, title.frames[0], W / 2.0, y, 0, 0.85 + 0.15 * in);
            if (b.sub() != null) Draw.spaced(g, b.sub().toUpperCase(), Theme.bold(15), Theme.a(b.color(), 0.95), W / 2.0, y + 38, 2.5, Draw.CENTER);
            g.setComposite(c);
            i++;
            if (i >= 2) break;
        }
    }

    private void bossWarning(Graphics2D g) {
        double st = w.stateTime;
        double a = Math.min(1, st / 0.3) * (st > 2.4 ? Math.max(0, 1 - (st - 2.4) / 0.4) : 1);
        Composite c = g.getComposite();
        g.setComposite(Sprite.Alpha.get(a));
        double pulse = 0.5 + 0.5 * Math.sin(st * 10);
        g.setColor(Theme.a(Theme.RED, (settings.reduceFlashes ? 0.05 : 0.12) * pulse));
        g.fillRect(0, 0, W, H);
        for (int band = 0; band < 2; band++) {
            double by = band == 0 ? 170 : 360;
            g.setColor(Theme.a(Color.BLACK, 0.65));
            g.fillRect(0, (int) by, W, 46);
            g.setColor(Theme.RED);
            double off = (st * 160 * (band == 0 ? 1 : -1)) % 60;
            for (double x = -60 + off; x < W + 60; x += 60) {
                java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
                p.moveTo(x, by); p.lineTo(x + 26, by); p.lineTo(x + 26 + 20, by + 46); p.lineTo(x + 20, by + 46); p.closePath();
                g.setColor(Theme.a(Theme.RED, 0.55));
                g.fill(p);
            }
        }
        Sprite warn = Draw.glowText("WARNING", Theme.display(64), Color.WHITE, Theme.RED, 16);
        warn.draw(g, W / 2.0, 286);
        g.setComposite(c);
    }
}
