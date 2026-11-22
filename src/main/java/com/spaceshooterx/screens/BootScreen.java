package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.gfx.*;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.util.concurrent.atomic.AtomicInteger;

/** Logo reveal + real asset loading (on a worker thread so the animation stays at 60 fps). */
public final class BootScreen extends Screen {
    private static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;
    private static final String[] TIPS = {
        "Hold SHIFT for precision mode: slower movement and a visible hitbox.",
        "Wardens shield nearby ships. Destroy them first.",
        "Power cores raise your weapon power. Hull hits cost one level.",
        "Nova bombs erase every enemy projectile on screen.",
        "Chain kills quickly to climb to the x8 score multiplier.",
        "Every purchase in the shop changes how your ship flies.",
    };

    private final java.util.List<Assets.Task> tasks;
    private volatile String current = "Starting up";
    private final AtomicInteger done = new AtomicInteger();
    private volatile Throwable failure;
    private double shown;
    private boolean leaving;

    public BootScreen(GameApp app) {
        super(app);
        tasks = Assets.bootTasks(app.profile().ship(), app.profile().skin(app.profile().ship()));
        Thread t = new Thread(() -> {
            try {
                for (Assets.Task task : tasks) {
                    current = task.label();
                    task.work().run();
                    done.incrementAndGet();
                }
                current = "Composing soundtrack";
                MenuScreen.backdrop();
            } catch (Throwable e) {
                failure = e;
                e.printStackTrace();
            }
        }, "asset-loader");
        t.setDaemon(true);
        t.start();
    }

    @Override public Music music() { return Music.MENU; }

    private double progress() {
        double assets = done.get() / (double) tasks.size();
        return Math.min(1, assets * 0.8 + SoundManager.musicProgress() * 0.2 + (app.isHeadless() ? 0.2 : 0));
    }

    private boolean ready() {
        boolean music = app.isHeadless() || SoundManager.musicProgress() > 0;
        return done.get() == tasks.size() && music && time > 2.6;
    }

    @Override
    public void update(double dt) {
        shown = Ease.approach(shown, progress(), 6, dt);
        if (done.get() >= 4) MenuScreen.backdrop().update(dt);
        if (failure != null) throw new IllegalStateException("Asset loading failed", failure);
        if (!focused || leaving || !ready()) return;
        var in = app.input();
        if (in.anyPressed()) {
            leaving = true;
            SoundManager.play(Sfx.STAGE_START);
            app.screens().go(new MainMenuScreen(app));
        }
    }

    /** Test hook: true once every asset group has been built. */
    public boolean loaded() { return done.get() == tasks.size(); }

    @Override
    public void render(Graphics2D g) {
        g.setColor(Theme.BG);
        g.fillRect(0, 0, W, H);
        if (done.get() >= 4) {
            Composite c = g.getComposite();
            g.setComposite(Sprite.Alpha.get(Ease.outCubic((time - 0.3) / 1.5) * 0.9));
            MenuScreen.renderBackdrop(g, app.settings().quality);
            g.setComposite(c);
        }
        double cx = W / 2.0, cy = H / 2.0 - 70;
        // emblem: scale in with a flash ring
        double e = Ease.outBack((time - 0.1) / 0.9);
        if (done.get() >= 2 && e > 0) {
            Sprite emblem = Assets.emblem(150, true);
            double ring = Ease.outCubic((time - 0.3) / 0.8);
            if (ring > 0 && ring < 1) {
                g.setStroke(Draw.stroke(3));
                g.setColor(Theme.a(Theme.CYAN, 1 - ring));
                double r = 60 + ring * 220;
                g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            }
            emblem.draw(g, emblem.frame(time), cx, cy, 0, 0.6 + 0.4 * e);
        }
        // wordmark reveal
        double wm = Ease.outCubic((time - 0.9) / 0.8);
        if (wm > 0) {
            Sprite word = Draw.glowText("SPACE SHOOTER X", Theme.display(54), Color.WHITE, Theme.CYAN, 14);
            Shape clip = g.getClip();
            g.clipRect((int) (cx - word.w / 2), 0, (int) (word.w * wm), H);
            word.draw(g, cx, cy + 140);
            g.setClip(clip);
            Draw.spaced(g, GameConfig.SUBTITLE.toUpperCase(), Theme.bold(16), Theme.a(Theme.CYAN, wm), cx, cy + 186, 7, Draw.CENTER);
        }
        // loading bar / prompt
        double by = H - 120;
        if (!ready()) {
            double bw = 420;
            Draw.bar(g, cx - bw / 2, by, bw, 6, shown, Theme.CYAN, Theme.VIOLET);
            Draw.text(g, current.toUpperCase() + "...", Theme.bold(14), Theme.TEXT_2, cx - bw / 2, by - 14, Draw.LEFT);
            Draw.text(g, Math.round(shown * 100) + "%", Theme.bold(14), Theme.CYAN, cx + bw / 2, by - 14, Draw.RIGHT);
        } else {
            double p = 0.55 + 0.45 * Math.sin(time * 4);
            Draw.spaced(g, "PRESS ANY KEY TO START", Theme.bold(20), Theme.a(Theme.TEXT, p), cx, by + 6, 4, Draw.CENTER);
        }
        String tip = TIPS[(int) (time / 4) % TIPS.length];
        Draw.text(g, tip, Theme.medium(16), Theme.TEXT_3, cx, H - 60, Draw.CENTER);
        Draw.text(g, "v" + GameConfig.VERSION, Theme.semi(13), Theme.TEXT_3, W - 24, H - 20, Draw.RIGHT);
    }
}
