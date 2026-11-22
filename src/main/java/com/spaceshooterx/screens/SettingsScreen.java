package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.Difficulty;
import com.spaceshooterx.engine.Action;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.save.Settings;
import com.spaceshooterx.save.Storage;
import com.spaceshooterx.ui.Button;
import com.spaceshooterx.ui.Controls;
import com.spaceshooterx.ui.TabBar;
import com.spaceshooterx.ui.Widget;

import java.awt.*;

/** All player preferences. Changes apply instantly and are saved when leaving the screen. */
public final class SettingsScreen extends MenuScreen {
    private final boolean overlay;
    private final TabBar tabs;
    private static final double X = 260, Wd = 760, ROW = 56;

    public SettingsScreen(GameApp app, boolean overlay) {
        super(app, "SETTINGS", "Tune the experience");
        this.overlay = overlay;
        tabs = new TabBar(260, 108, 152, 42, new String[] { "AUDIO", "DISPLAY", "GAMEPLAY", "CONTROLS", "DATA" },
            new String[] { "audio", "display", "gameplay", "keyboard", "data" });
        build();
    }

    @Override public boolean overlay() { return overlay; }

    @Override public Music music() { return overlay ? null : Music.MENU; }

    private void build() {
        ui.clear();
        addBackButton();
        Settings s = app.settings();
        double y = 176;
        switch (tabs.index()) {
            case 0 -> {
                ui.add(new Controls.Slider(X, y, Wd, ROW - 6, "Master Volume", "audio", () -> s.masterVolume, v -> s.masterVolume = v));
                ui.add(new Controls.Slider(X, y += ROW, Wd, ROW - 6, "Music", "music", () -> s.musicVolume, v -> s.musicVolume = v));
                ui.add(new Controls.Slider(X, y += ROW, Wd, ROW - 6, "Sound Effects", "audio", () -> s.sfxVolume, v -> {
                    s.sfxVolume = v;
                    SoundManager.play(Sfx.PICKUP_CREDIT);
                }));
            }
            case 1 -> {
                ui.add(new Controls.Toggle(X, y, Wd, ROW - 6, "Fullscreen  (F11)", "fullscreen", () -> s.fullscreen, v -> app.setFullscreen(v)));
                ui.add(new Controls.Choice(X, y += ROW, Wd, ROW - 6, "Graphics Quality", "display", new String[] { "Low", "Medium", "High" },
                    () -> s.quality.ordinal(), v -> s.quality = Settings.Quality.values()[v], null));
                ui.add(new Controls.Choice(X, y += ROW, Wd, ROW - 6, "Frame Rate", "clock", new String[] { "60 FPS", "30 FPS (low-end)" },
                    () -> s.fps30 ? 1 : 0, v -> s.fps30 = v == 1, null));
                ui.add(new Controls.Toggle(X, y += ROW, Wd, ROW - 6, "Show FPS Counter", "stats", () -> s.showFps, v -> s.showFps = v));
                ui.add(new Controls.Choice(X, y += ROW, Wd, ROW - 6, "Renderer (restart to apply)", "settings",
                    new String[] { "Accelerated", "Compatibility" }, () -> s.renderer.ordinal(), v -> s.renderer = Settings.Renderer.values()[v], null));
            }
            case 2 -> {
                ui.add(new Controls.Choice(X, y, Wd, ROW - 6, "Difficulty", "warning", new String[] { "Cadet", "Pilot", "Veteran", "Ace" },
                    () -> s.difficulty.ordinal(), v -> s.difficulty = Difficulty.values()[v], v -> Difficulty.values()[v].getColor()));
                ui.add(new Controls.Toggle(X, y += ROW, Wd, ROW - 6, "Auto-Fire", "firerate", () -> s.autoFire, v -> s.autoFire = v));
                ui.add(new Controls.Toggle(X, y += ROW, Wd, ROW - 6, "Mouse Steering (ship follows cursor, click to fire)", "mouse", () -> s.mouseControl, v -> s.mouseControl = v));
                ui.add(new Controls.Toggle(X, y += ROW, Wd, ROW - 6, "Controller Vibration", "target", () -> s.vibration, v -> {
                    s.vibration = v;
                    if (v) app.input().rumble(0.4, 0.4, 0.25);
                }));
                ui.add(new Controls.Choice(X, y += ROW, Wd, ROW - 6, "Screen Shake", "target", new String[] { "Off", "Reduced", "Full" },
                    () -> s.shake.ordinal(), v -> s.shake = Settings.Shake.values()[v], null));
                ui.add(new Controls.Toggle(X, y += ROW, Wd, ROW - 6, "Reduce Flashing Effects", "eye", () -> s.reduceFlashes, v -> s.reduceFlashes = v));
                ui.add(new Controls.Toggle(X, y += ROW, Wd, ROW - 6, "Damage Numbers", "damage", () -> s.damageNumbers, v -> s.damageNumbers = v));
                ui.add(new Controls.Toggle(X, y += ROW, Wd, ROW - 6, "High-Contrast Enemy Bullets", "eye", () -> s.highContrastBullets, v -> s.highContrastBullets = v));
            }
            case 3 -> {
                for (Action a : Action.values()) ui.add(new Controls.KeyBind(X, y, Wd, 46, a, s)).hint = "Enter to rebind, Backspace to clear";
                y = 176;
                int i = 0;
                for (Widget w : ui.widgets()) {
                    if (w instanceof Controls.KeyBind) { w.y = y + i * 48; i++; }
                }
                ui.add(Button.of(X + Wd - 220, 176 + i * 48 + 8, 220, 42, "RESET TO DEFAULTS", "restart", Button.Style.SECONDARY, () -> {
                    s.resetBindings();
                    SoundManager.play(Sfx.UI_TOGGLE);
                }));
            }
            default -> {
                ui.add(Button.of(X, y + 120, 360, 50, "RESET SETTINGS", "restart", Button.Style.SECONDARY, () ->
                    app.screens().push(Dialog.confirm(app, "Reset settings?", "Restore every setting to its default\nVolumes, display, gameplay and key bindings.",
                        "restart", Theme.AMBER, "Reset", () -> {
                            Settings d = new Settings();
                            s.masterVolume = d.masterVolume; s.musicVolume = d.musicVolume; s.sfxVolume = d.sfxVolume;
                            s.quality = d.quality; s.showFps = d.showFps; s.shake = d.shake; s.reduceFlashes = d.reduceFlashes;
                            s.damageNumbers = d.damageNumbers; s.autoFire = d.autoFire; s.mouseControl = d.mouseControl; s.vibration = d.vibration;
                            s.highContrastBullets = d.highContrastBullets; s.difficulty = d.difficulty;
                            s.resetBindings();
                            if (s.fullscreen) app.setFullscreen(false);
                            s.save();
                        }))));
                Button wipe = ui.add(Button.of(X + 400, y + 120, 360, 50, "ERASE ALL PROGRESS", "trash", Button.Style.DANGER, () ->
                    app.screens().push(Dialog.confirm(app, "Erase all progress?", "This cannot be undone\nCredits, ships, upgrades, stars, achievements and records will be deleted.",
                        "trash", Theme.RED, "Erase", () -> app.screens().push(Dialog.confirm(app, "Are you absolutely sure?",
                            "Last chance\nYour pilot record will be wiped permanently.", "warning", Theme.RED, "Erase forever", this::wipe))))));
                wipe.accent = Theme.RED;
            }
        }
        ui.setFocus(ui.widgets().size() > 1 ? ui.widgets().get(1) : null);
    }

    private void wipe() {
        app.profile().reset();
        SoundManager.play(Sfx.SHIELD_DOWN);
        app.screens().toast("PROGRESS ERASED", "A new pilot career begins", "trash", Theme.RED);
        app.screens().go(new MainMenuScreen(app));
    }

    @Override
    protected void back() {
        app.settings().save();
        SoundManager.play(Sfx.UI_BACK);
        if (overlay) app.screens().pop(this);
        else app.screens().go(new MainMenuScreen(app));
    }

    @Override
    protected void tick(double dt, boolean handled) {
        if (!ui.capturing() && tabs.update(dt, app.input(), focused)) {
            app.settings().save();
            build();
        }
    }

    @Override protected String[] footerHints() {
        if (tabs.index() == 3 && !app.input().usingPad()) return new String[] { "ENTER", "Rebind", "BACKSPACE", "Clear key", "Q / E", "Tabs", "ESC", "Back" };
        return new String[] { "ARROWS", "Navigate / Adjust", "Q / E", "Tabs", "ESC", "Save & back" };
    }

    @Override
    public void render(Graphics2D g) {
        if (overlay) {
            Draw.scrim(g, 0.92, W, H);
            renderHeader(g);
            draw(g);
            ui.render(g);
            renderFooter(g);
        } else {
            super.render(g);
        }
    }

    @Override protected void renderChips(Graphics2D g) { if (!overlay) super.renderChips(g); }

    @Override
    protected void draw(Graphics2D g) {
        tabs.render(g);
        Draw.panel(g, X - 20, 160, Wd + 40, 480, null, 0.6);
        if (tabs.index() == 4) {
            Draw.text(g, "SAVE DATA", Theme.bold(13), Theme.TEXT_3, X, 196, Draw.LEFT);
            Draw.text(g, "Your progress is saved automatically after every mission and purchase.", Theme.medium(17), Theme.TEXT_2, X, 226, Draw.LEFT);
            Draw.text(g, Storage.dir().toString(), Theme.semi(16), Theme.CYAN, X, 256, Draw.LEFT);
            Draw.text(g, "A backup copy is kept and restored automatically if a save is ever damaged.", Theme.medium(15), Theme.TEXT_3, X, 282, Draw.LEFT);
        }
        if (tabs.index() == 3) {
            boolean pad = app.input().pad().connected();
            Draw.text(g, pad ? "CONTROLLER CONNECTED" : (com.spaceshooterx.engine.Gamepad.supported() ? "NO CONTROLLER DETECTED" : "CONTROLLERS NOT SUPPORTED ON THIS SYSTEM"),
                Theme.bold(13), pad ? Theme.GREEN : Theme.TEXT_3, X, 626, Draw.LEFT);
            Draw.text(g, "Xbox-style controllers: L-stick move, A/RT fire, LT precision, RB ability, LB bomb, START pause.",
                Theme.medium(14), Theme.TEXT_3, X + 260, 626, Draw.LEFT);
        }
        if (tabs.index() == 1) {
            Draw.text(g, "For older or low-end laptops: Low quality + 30 FPS. Gameplay speed is identical at either frame rate.",
                Theme.medium(15), Theme.TEXT_3, X, 470, Draw.LEFT);
            Draw.text(g, "Current: " + Math.round(app.fps()) + " FPS  ·  " + com.spaceshooterx.gfx.Images.pipelineName() + " renderer",
                Theme.semi(15), Theme.CYAN, X, 494, Draw.LEFT);
        }
    }
}
