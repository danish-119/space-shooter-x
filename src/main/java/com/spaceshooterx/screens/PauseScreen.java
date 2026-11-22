package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.engine.Action;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.game.RunResult;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.ui.Button;
import com.spaceshooterx.ui.UiGroup;

import java.awt.*;

/** Pause overlay: resume, restart, settings, abandon, plus a live mission status card. */
public final class PauseScreen extends Screen {
    private static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;
    private final PlayScreen play;
    private final UiGroup ui = new UiGroup();

    public PauseScreen(GameApp app, PlayScreen play) {
        super(app);
        this.play = play;
        double x = 250, y = 250, w = 320, h = 54, gap = 10;
        Button resume = ui.add(Button.of(x, y, w, h, "RESUME", "play", Button.Style.PRIMARY, this::resumeGame));
        ui.add(Button.of(x, y += h + gap, w, h, "RESTART MISSION", "restart", Button.Style.SECONDARY, () ->
            app.screens().push(Dialog.confirm(app, "Restart mission?", "Start this mission again\nProgress in the current attempt will be lost.",
                "restart", Theme.AMBER, "Restart", () -> {
                    app.screens().pop(this);
                    play.restart();
                }))));
        ui.add(Button.of(x, y += h + gap, w, h, "SETTINGS", "settings", Button.Style.SECONDARY, () -> app.screens().push(new SettingsScreen(app, true))));
        ui.add(Button.of(x, y += h + gap, w, h, "MANUAL", "help", Button.Style.SECONDARY, () -> app.screens().push(new ManualScreen(app, true))));
        Button quit = ui.add(Button.of(x, y += h + gap, w, h, "ABANDON MISSION", "quit", Button.Style.DANGER, () ->
            app.screens().push(Dialog.confirm(app, "Abandon mission?", "Return to base\nCredits collected in this attempt will be lost.",
                "quit", Theme.RED, "Abandon", this::abandon))));
        quit.accent = Theme.RED;
        ui.setFocus(resume);
    }

    private void resumeGame() {
        SoundManager.play(Sfx.UI_BACK);
        app.screens().pop(this);
    }

    private void abandon() {
        app.screens().go(play.world().mode == World.Mode.CAMPAIGN ? new CampaignScreen(app, play.world().stage.index) : new MainMenuScreen(app));
    }

    @Override public boolean overlay() { return true; }

    @Override
    public void update(double dt) {
        boolean handled = ui.update(dt, app.input(), focused);
        if (focused && !handled && (app.input().back() || app.input().pressed(Action.PAUSE))) resumeGame();
    }

    @Override
    public void render(Graphics2D g) {
        double a = Ease.outCubic(time / 0.2);
        Draw.scrim(g, 0.82 * a, W, H);
        Sprite title = Draw.glowText("PAUSED", Theme.display(56), Color.WHITE, Theme.CYAN, 14);
        title.draw(g, 410, 180);
        ui.render(g);
        // mission status card
        World w = play.world();
        double x = 660, y = 250, cw = 380, ch = 310;
        Draw.panel(g, x, y, cw, ch, w.currentSector().color);
        Draw.text(g, w.mode == World.Mode.CAMPAIGN ? "MISSION " + w.stage.code() : "SURVIVAL", Theme.bold(13), w.currentSector().color, x + 24, y + 34, Draw.LEFT);
        Draw.text(g, w.mode == World.Mode.CAMPAIGN ? w.stage.name.toUpperCase() : "WAVE " + w.stats.wave, Theme.display(22), Theme.TEXT, x + 24, y + 66, Draw.LEFT);
        String[][] rows = {
            { "Score", String.format("%,d", w.stats.score) },
            { "Enemies destroyed", String.valueOf(w.stats.kills) },
            { "Credits collected", String.format("%,d", w.stats.credits) },
            { "Best chain", String.valueOf(w.stats.bestChain) },
            { "Time", String.format("%d:%02d", (int) w.stats.time / 60, (int) w.stats.time % 60) },
        };
        double ry = y + 104;
        for (String[] r : rows) {
            Draw.text(g, r[0], Theme.semi(17), Theme.TEXT_2, x + 24, ry, Draw.LEFT);
            Draw.text(g, r[1], Theme.bold(18), Theme.TEXT, x + cw - 24, ry, Draw.RIGHT);
            ry += 30;
        }
        if (w.mode == World.Mode.CAMPAIGN) {
            boolean met = RunResult.objectiveMet(w);
            Draw.divider(g, x + 20, ry - 6, cw - 40, Theme.PANEL_EDGE);
            Assets.drawIcon(g, met ? "star" : "star_empty", x + 24, ry + 6, 20, met ? Theme.AMBER : Theme.TEXT_3);
            Draw.text(g, w.stage.objectiveText(), Theme.semi(15), met ? Theme.AMBER : Theme.TEXT_2, x + 52, ry + 22, Draw.LEFT);
            Draw.text(g, RunResult.objectiveProgress(w), Theme.bold(15), met ? Theme.AMBER : Theme.TEXT, x + cw - 24, ry + 22, Draw.RIGHT);
        }
        Draw.text(g, "ESC  Resume", Theme.semi(15), Theme.TEXT_3, W / 2.0, H - 40, Draw.CENTER);
    }
}
