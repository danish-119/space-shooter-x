package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.Sector;
import com.spaceshooterx.data.StageDef;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Profile;

import java.awt.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mission loading card shown before every mission: sector art, mission name, objectives and a tip, while the
 * sector's assets are prepared on a worker thread with a real progress bar. Continues automatically.
 */
public final class LoadingScreen extends Screen {
    private static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;
    private static final String[] TIPS = {
        "Hold Precision Mode to slow down and reveal your hitbox when threading bullet patterns.",
        "Wardens make nearby ships take 70% less damage. Shoot them first.",
        "A Nova bomb erases every enemy projectile on screen. Save one for the boss.",
        "Your shield recharges after a few seconds without damage. Hull does not.",
        "Hull hits cost one weapon power level. Dodging keeps your guns strong.",
        "Bosses change tactics at 66% and 33% health. Watch for the warning flash.",
        "Shoot proximity mines from a distance: they burst into shrapnel when you get close.",
        "Lancers paint a red line before firing. Step sideways, not back.",
        "Chain kills within 2.6 seconds to climb toward the x8 multiplier.",
        "The Salvage Rig multiplies every credit you pick up. It pays for itself.",
    };

    private final StageDef stage;
    private final Sector sector;
    private final List<Assets.Task> tasks;
    private final AtomicInteger done = new AtomicInteger();
    private volatile String current = "";
    private volatile Throwable failure;
    private double shown;
    private boolean leaving;
    private final String tip;

    /** {@code stage == null} loads Survival. */
    public LoadingScreen(GameApp app, StageDef stage) {
        super(app);
        this.stage = stage;
        this.sector = stage != null ? stage.sector : Sector.KEPLER;
        Profile p = app.profile();
        this.tasks = Assets.sectorTasks(sector, p.ship(), p.skin(p.ship()));
        this.tip = TIPS[(int) (Math.random() * TIPS.length)];
    }

    @Override
    public void enter() {
        Thread t = new Thread(() -> {
            try {
                for (Assets.Task task : tasks) {
                    current = task.label();
                    task.work().run();
                    done.incrementAndGet();
                }
            } catch (Throwable e) {
                failure = e;
            }
        }, "mission-loader");
        t.setDaemon(true);
        t.start();
    }

    @Override public Music music() { return null; } // let the menu music fade under the transition

    private double progress() { return done.get() / (double) tasks.size(); }

    public boolean loaded() { return done.get() == tasks.size(); }

    @Override
    public void update(double dt) {
        if (failure != null) throw new IllegalStateException("Mission loading failed", failure);
        shown = Ease.approach(shown, progress(), 7, dt);
        // hold the card long enough to read, then go
        if (!leaving && loaded() && shown > 0.985 && time > 2.2) {
            leaving = true;
            app.screens().go(new PlayScreen(app, stage));
        }
    }

    @Override
    public void render(Graphics2D g) {
        g.setColor(Theme.BG);
        g.fillRect(0, 0, W, H);
        double a = Ease.outCubic(time / 0.6);
        // sector backdrop, slowly drifting
        Sprite bg = Assets.background(sector.background);
        int off = (int) ((time * 12) % 1920);
        Composite c = g.getComposite();
        g.setComposite(Sprite.Alpha.get(0.85 * a));
        g.drawImage(bg.frames[0], 0, off - 1920, W, 1920, null);
        g.drawImage(bg.frames[0], 0, off, W, 1920, null);
        g.setComposite(c);
        g.setPaint(new GradientPaint(0, 0, Theme.a(Theme.BG, 0.95), W * 0.62f, 0, Theme.a(Theme.BG, 0.2)));
        g.fillRect(0, 0, W, H);

        // planet, large on the right
        Sprite planet = Assets.planet(sector.planet, 90);
        Sprite bigPlanet = done.get() >= 2 ? Assets.planet(sector.planet, 260) : planet;
        double pr = Ease.outCubic((time - 0.1) / 1.2);
        bigPlanet.drawAlpha(g, W - 260 + (1 - pr) * 120, H / 2.0 - 40, 0, time * 0.02, 1.6, (float) (pr * 0.95));

        // mission card
        double x = 90, slide = (1 - Ease.outCubic(time / 0.5)) * -60;
        Draw.spaced(g, stage != null ? "SECTOR " + (sector.ordinal() + 1) + "  ·  " + sector.title.toUpperCase() : "SURVIVAL MODE",
            Theme.bold(16), sector.color, x + slide, 190, 4, Draw.LEFT);
        String name = stage != null ? stage.code() + "  " + stage.name.toUpperCase() : "ENDLESS ASSAULT";
        Sprite title = Draw.glowText(name, Theme.display(46), Color.WHITE, sector.color, 12);
        title.drawAlpha(g, x + slide + title.w / 2 - 12, 240, 0, 0, 1, (float) a);
        Draw.divider(g, x, 282, 520, sector.color);
        double y = 318;
        if (stage != null) {
            Draw.paragraph(g, sector.blurb, Theme.medium(18), Theme.TEXT_2, x, y, 520, 24);
            y += 70;
            String[] req = { "Clear the mission", "Finish with at least 50% hull", stage.objectiveText() };
            int have = app.profile().stars(stage.index);
            for (int i = 0; i < 3; i++) {
                Assets.drawIcon(g, i < have ? "star" : "star_empty", x, y + i * 32 - 16, 20, i < have ? Theme.AMBER : Theme.TEXT_3);
                Draw.text(g, req[i], Theme.semi(18), Theme.TEXT, x + 32, y + i * 32, Draw.LEFT);
            }
            y += 110;
            if (stage.boss) Draw.tag(g, "BOSS: " + sector.boss.title.toUpperCase(), x, y, Theme.RED, 14, true);
            else Draw.tag(g, sector.hazards.get(0).title.toUpperCase(), x, y, sector.color, 14, false);
        } else {
            Draw.paragraph(g, "Endless waves sweep through every sector. A boss arrives every fifth wave. Survive as long as you can.",
                Theme.medium(18), Theme.TEXT_2, x, y, 520, 24);
            Draw.text(g, "Best wave " + app.profile().stat(Profile.SURVIVAL_BEST_WAVE), Theme.bold(20), Theme.MAGENTA, x, y + 80, Draw.LEFT);
        }

        // progress
        double by = H - 120, bw = 520;
        Draw.text(g, (loaded() ? "READY FOR LAUNCH" : current.toUpperCase() + "...").replace("......", "..."), Theme.bold(14),
            loaded() ? Theme.CYAN : Theme.TEXT_2, x, by - 14, Draw.LEFT);
        Draw.text(g, Math.round(shown * 100) + "%", Theme.bold(14), Theme.CYAN, x + bw, by - 14, Draw.RIGHT);
        Draw.bar(g, x, by, bw, 6, shown, sector.color, Theme.CYAN);
        Assets.drawIcon(g, "info", x, H - 76, 18, Theme.TEXT_3);
        Draw.paragraph(g, tip, Theme.medium(16), Theme.TEXT_3, x + 28, H - 62, 700, 20);
    }
}
