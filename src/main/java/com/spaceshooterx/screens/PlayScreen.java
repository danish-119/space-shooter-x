package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.Sector;
import com.spaceshooterx.data.StageDef;
import com.spaceshooterx.engine.Action;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.game.Loadout;
import com.spaceshooterx.game.RunResult;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.*;

import java.awt.*;

/** A mission in progress: drives the world, the backdrop, the HUD and the pause menu. */
public final class PlayScreen extends Screen {
    private static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;
    private final StageDef stage;
    private World world;
    private Hud hud;
    private SpaceBackground bg;
    private boolean settled;
    /** Development hook (benchmark autopilot); never set by the game itself. */
    public static volatile java.util.function.Consumer<World> devHook;
    /** Dev profiling accumulators: backdrop ms, world ms, HUD ms, frame count (only filled while devHook is set). */
    public static final double[] PROFILE = new double[4];
    public static volatile boolean AA_OFF_FOR_TEST;

    /** {@code stage == null} starts Survival. */
    public PlayScreen(GameApp app, StageDef stage) {
        super(app);
        this.stage = stage;
    }

    public World world() { return world; }

    @Override
    public void enter() {
        // built while the old screen is still shown (the crossfade starts afterwards), so loading cost is hidden
        Sector s = stage != null ? stage.sector : Sector.KEPLER;
        Assets.warmSector(s);
        world = new World(stage != null ? World.Mode.CAMPAIGN : World.Mode.SURVIVAL, stage, Loadout.from(app.profile()), app.settings());
        hud = new Hud(world, app.settings());
        bg = new SpaceBackground(s.background, s.planet, s.color);
        bg.setSpeedNow(9);
        bg.warp(1);
        SoundManager.play(Sfx.STAGE_START);
        SoundManager.play(Sfx.WARP, 0, 0.6, 1.2);
        if (stage != null) world.banner(stage.code() + "  " + stage.name.toUpperCase(), stage.objectiveText(), s.color);
        else world.banner("SURVIVAL", "How long can you last?", Theme.MAGENTA);
        app.setCursorHidden(!app.settings().mouseControl);
    }

    @Override
    public void exit() {
        app.setCursorHidden(false);
        SoundManager.setDuck(false);
    }

    @Override
    public Music music() {
        if (stage == null) return Music.BATTLE_B;
        return stage.sector.ordinal() < 2 ? Music.BATTLE_A : Music.BATTLE_B;
    }

    @Override
    public void focusLost() {
        if (focused && world != null && !world.finished()) pause();
    }

    @Override
    public void resume() {
        app.setCursorHidden(!app.settings().mouseControl);
        SoundManager.setDuck(false);
        world.particles.setQuality(app.settings().quality);
    }

    private void pause() {
        SoundManager.play(Sfx.UI_CLICK);
        SoundManager.setDuck(true);
        app.setCursorHidden(false);
        app.screens().push(new PauseScreen(app, this));
    }

    void restart() {
        app.screens().go(new LoadingScreen(app, stage));
    }

    @Override
    public void update(double dt) {
        if (world == null) return;
        if (!focused) return; // paused under an overlay
        if (app.input().pressed(Action.PAUSE) && world.state != World.State.FINISHED) {
            pause();
            return;
        }
        if (devHook != null) devHook.accept(world);
        world.update(dt, app.input());
        hud.update(dt);
        if (world.sectorChanged) {
            world.sectorChanged = false;
            Sector s = world.currentSector();
            Assets.warmSector(s);
            bg = new SpaceBackground(s.background, s.planet, s.color);
            bg.setSpeedNow(6);
            bg.warp(1);
            SoundManager.play(Sfx.WARP);
        }
        autoQuality(dt);
        prewarmNextSector();
        if (world.outro()) bg.warp(9);
        bg.update(dt);
        if (world.finished() && !settled) {
            settled = true;
            RunResult r = RunResult.settle(world, app.profile());
            app.screens().go(new ResultsScreen(app, r));
        }
    }

    @Override
    public void render(Graphics2D g) {
        if (world == null) {
            g.setColor(Theme.BG);
            g.fillRect(0, 0, W, H);
            return;
        }
        long t0 = System.nanoTime();
        // Vector anti-aliasing is rasterised on the CPU by Java2D (even on OpenGL) and dominates frame time
        // in combat; sprites and text stay smooth without it, so it is only kept on High quality.
        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        if (AA_OFF_FOR_TEST || app.settings().quality != com.spaceshooterx.save.Settings.Quality.HIGH) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        }
        bg.render(g, app.settings().quality);
        long t1 = System.nanoTime();
        double sx = world.fx.shakeX(), sy = world.fx.shakeY();
        g.translate(sx, sy);
        world.render(g);
        g.translate(-sx, -sy);
        long t2 = System.nanoTime();
        world.fx.renderFlash(g);
        double hudAlpha = world.state == World.State.INTRO ? Ease.outCubic((world.stateTime - 0.6) / 0.8) : 1;
        if (world.state == World.State.OUTRO) hudAlpha = Math.max(0, 1 - world.stateTime / 0.8);
        if (world.state == World.State.DEAD) hudAlpha = Math.max(0, 1 - world.stateTime / 1.2);
        hud.render(g, Math.max(0, hudAlpha));
        long t3 = System.nanoTime();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
        if (devHook != null) {
            PROFILE[0] += (t1 - t0) / 1e6;
            PROFILE[1] += (t2 - t1) / 1e6;
            PROFILE[2] += (t3 - t2) / 1e6;
            PROFILE[3]++;
        }
        if (world.state == World.State.OUTRO && world.stateTime > 1.8) {
            g.setColor(Theme.a(Theme.BG, Math.min(1, (world.stateTime - 1.8) / 0.8)));
            g.fillRect(0, 0, W, H);
        }
    }

    private int prewarmedFor = -1;

    /** Survival moves to a new sector every 5 waves: build its art in the background two waves early. */
    private void prewarmNextSector() {
        if (world.mode != World.Mode.SURVIVAL) return;
        int wave = world.stats.wave;
        if (wave % 5 != 3 || prewarmedFor == wave) return;
        prewarmedFor = wave;
        Sector next = Sector.values()[((wave + 2) / 5) % Sector.values().length];
        Thread t = new Thread(() -> Assets.warmSector(next), "sector-prewarm");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private double perfTime, perfSum;
    private int perfSamples;

    /**
     * First-run performance check: after ~10 s of real combat, if the machine cannot hold the frame rate,
     * step graphics quality down (and to 30 fps on very weak laptops). Runs once per install.
     */
    private void autoQuality(double dt) {
        var s = app.settings();
        if (s.qualityAutoChecked || app.isHeadless() || world.state != World.State.PLAYING) return;
        if (s.fps30) { s.qualityAutoChecked = true; return; } // the player already chose the low-end setup
        perfTime += dt;
        if (perfTime < 4) return; // skip warm-up (JIT, first-use caches)
        perfSum += app.fps();
        perfSamples++;
        if (perfTime < 12) return;
        double avg = perfSum / perfSamples;
        s.qualityAutoChecked = true;
        if (avg < 40) {
            s.quality = com.spaceshooterx.save.Settings.Quality.LOW;
            s.fps30 = true;
            app.screens().toast("PERFORMANCE", "Low quality, 30 FPS for smooth play", "display", Theme.AMBER);
        } else if (avg < 52 && s.quality == com.spaceshooterx.save.Settings.Quality.HIGH) {
            s.quality = com.spaceshooterx.save.Settings.Quality.MEDIUM;
            app.screens().toast("PERFORMANCE", "Graphics set to Medium for smooth play", "display", Theme.AMBER);
        }
        world.particles.setQuality(s.quality);
        s.save();
    }

    /** Test hook: forces the mission to end (used by automated smoke tests). */
    public boolean settled() { return settled; }
}
