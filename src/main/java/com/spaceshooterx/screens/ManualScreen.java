package com.spaceshooterx.screens;

import com.spaceshooterx.data.*;
import com.spaceshooterx.engine.Action;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.ui.TabBar;

import java.awt.*;

/** How to play: controls (from the live key bindings), combat rules, pickups and the enemy bestiary. */
public final class ManualScreen extends MenuScreen {
    private final TabBar tabs;
    private final boolean overlay;

    public ManualScreen(GameApp app) { this(app, false); }

    public ManualScreen(GameApp app, boolean overlay) {
        super(app, "PILOT MANUAL", "Everything you need to survive");
        addBackButton();
        tabs = new TabBar(255, 108, 154, 42, new String[] { "CONTROLS", "COMBAT", "PICKUPS", "BESTIARY", "CREDITS" },
            new String[] { "keyboard", "damage", "ability", "skull", "trophy" });
        ui.setFocus(backButton);
        this.overlay = overlay;
        app.profile().setSeenTutorial(true);
    }

    @Override public boolean overlay() { return overlay; }

    @Override public com.spaceshooterx.audio.Music music() { return overlay ? null : super.music(); }

    @Override
    protected void back() {
        if (!overlay) { super.back(); return; }
        com.spaceshooterx.audio.SoundManager.play(com.spaceshooterx.audio.Sfx.UI_BACK);
        app.screens().pop(this);
    }

    @Override
    public void render(Graphics2D g) {
        if (!overlay) { super.render(g); return; }
        Draw.scrim(g, 0.94, W, H);
        renderHeader(g);
        draw(g);
        ui.render(g);
        renderFooter(g);
    }

    @Override protected void renderChips(Graphics2D g) { if (!overlay) super.renderChips(g); }

    public static final String EMAIL = "mdanish.software.dev@gmail.com";
    public static final String LINKEDIN = "https://www.linkedin.com/in/danish-119gb/";
    public static final String GITHUB = "https://github.com/danish-119";
    private static final double CONTACT_W = 260, CONTACT_GAP = 20, CONTACT_Y = 466;

    @Override protected void tick(double dt, boolean handled) {
        if (tabs.update(dt, app.input(), focused)) rebuild();
    }

    /** The credits page adds contact buttons; other pages only need the back button. */
    private void rebuild() {
        ui.clear();
        addBackButton();
        if (tabs.index() == 4) {
            // keep in sync with the captions drawn under them in credits()
            double bw = CONTACT_W, gap = CONTACT_GAP, bx = W / 2.0 - (bw * 3 + gap * 2) / 2, by = CONTACT_Y;
            ui.add(com.spaceshooterx.ui.Button.of(bx, by, bw, 46, "EMAIL", "mail", com.spaceshooterx.ui.Button.Style.SECONDARY,
                () -> open("mailto:" + EMAIL))).hint = EMAIL;
            ui.add(com.spaceshooterx.ui.Button.of(bx + bw + gap, by, bw, 46, "LINKEDIN", "profile", com.spaceshooterx.ui.Button.Style.SECONDARY,
                () -> open(LINKEDIN))).hint = LINKEDIN;
            ui.add(com.spaceshooterx.ui.Button.of(bx + (bw + gap) * 2, by, bw, 46, "GITHUB", "code", com.spaceshooterx.ui.Button.Style.SECONDARY,
                () -> open(GITHUB))).hint = GITHUB;
        }
        ui.setFocus(backButton);
    }

    private void open(String uri) {
        if (app.isHeadless()) return;
        try {
            java.awt.Desktop d = java.awt.Desktop.getDesktop();
            if (uri.startsWith("mailto:")) d.mail(java.net.URI.create(uri));
            else d.browse(java.net.URI.create(uri));
        } catch (Exception | Error e) {
            app.screens().toast("COULD NOT OPEN", uri.replace("mailto:", ""), "info", Theme.AMBER);
        }
    }

    @Override protected String[] footerHints() { return new String[] { "Q / E", "Pages", "ESC", "Back" }; }

    @Override
    protected void draw(Graphics2D g) {
        tabs.render(g);
        double x = 60, y = 170, w = W - 120, h = 470;
        Draw.panel(g, x, y, w, h, Theme.CYAN, 0.85);
        switch (tabs.index()) {
            case 0 -> controls(g, x + 30, y + 30);
            case 1 -> combat(g, x + 30, y + 40, w - 60);
            case 2 -> pickups(g, x + 30, y + 30);
            case 3 -> bestiary(g, x + 30, y + 26);
            default -> credits(g, x, y, w, h);
        }
    }

    private void controls(Graphics2D g, double x, double y) {
        int i = 0;
        for (Action a : Action.values()) {
            double rx = x + (i / 5) * 560, ry = y + (i % 5) * 62;
            Draw.text(g, a.label, Theme.semi(20), Theme.TEXT, rx, ry + 26, Draw.LEFT);
            double kx = rx + 300;
            int[] k = app.settings().keys(a);
            for (int code : k) {
                if (code == java.awt.event.KeyEvent.VK_UNDEFINED) continue;
                kx += Draw.keycap(g, Action.keyName(code).toUpperCase(), kx, ry + 20, 30) + 10;
            }
            // controller button, right-aligned in the column
            double pw = Draw.keycapWidth(g, a.padLabel, 30);
            Draw.keycap(g, a.padLabel, rx + 530 - pw, ry + 20, 30);
            i++;
        }
        double ty = y + 330;
        Draw.text(g, "Keys can be rebound in Settings > Controls. Mouse steering and auto-fire are under Settings > Gameplay.",
            Theme.medium(17), Theme.TEXT_2, x, ty, Draw.LEFT);
        Draw.text(g, "Controllers (Xbox-style): plug in any time. Menus: D-pad / stick, A select, B back, LB / RB tabs.",
            Theme.medium(17), Theme.TEXT_2, x, ty - 28, Draw.LEFT);
        Draw.text(g, "F11 or Alt+Enter toggles fullscreen at any time. Losing window focus pauses the game automatically.",
            Theme.medium(17), Theme.TEXT_2, x, ty + 28, Draw.LEFT);
    }

    private void combat(Graphics2D g, double x, double y, double w) {
        String[][] items = {
            { "hull", "Hull and shield", "Your shield (blue) absorbs damage first and recharges after a few seconds without being hit. When hull (green) reaches zero the mission fails." },
            { "target", "Small hitbox", "Only the glowing core of your ship can be hit by projectiles. Hold Precision Mode to slow down and see it." },
            { "w_pulse", "Weapon power", "Power cores raise your weapon to power 5, adding streams, pellets or missiles. A hull hit costs one power level." },
            { "xp", "Combo multiplier", "Destroy ships in quick succession to build a chain. Every 6 kills raise the score multiplier, up to x8. Getting hit resets it." },
            { "bomb", "Nova bombs", "Erase every enemy projectile on screen and damage all enemies. You start each mission with 2 (more with the Bomb Bay)." },
            { "ability", "Special ability", "Each hull has its own ability on a cooldown: Overdrive, Phase Dash, Aegis, Chrono Field, EMP or Nova Burst." },
            { "star", "Stars", "1 star for clearing a stage, 1 for finishing with at least 50% hull, 1 for the stage's own objective." },
        };
        for (int i = 0; i < items.length; i++) {
            double col = i < 4 ? 0 : 1, rx = x + col * (w / 2 + 10), ry = y + (i % 4) * 104;
            g.setColor(Theme.a(Theme.CYAN, 0.12));
            g.fillOval((int) rx, (int) ry, 46, 46);
            Assets.drawIcon(g, items[i][0], rx + 11, ry + 11, 24, Theme.CYAN);
            Draw.text(g, items[i][1].toUpperCase(), Theme.bold(18), Theme.TEXT, rx + 62, ry + 18, Draw.LEFT);
            Draw.paragraph(g, items[i][2], Theme.medium(15), Theme.TEXT_2, rx + 62, ry + 40, w / 2 - 80, 18);
        }
    }

    private void pickups(Graphics2D g, double x, double y) {
        String[] desc = {
            "Raises weapon power by one level (max 5). At max power it is worth 1,000 points.",
            "Fires 40% faster for 8 seconds.",
            "Instantly refills your shield.",
            "Restores 30% of your hull.",
            "Pulls every pickup on screen to you and widens your tractor beam for 8 seconds.",
            "Adds one Nova bomb.",
            "Credits. Spend them in the shop. Bigger enemies drop more. The Salvage Rig increases every drop.",
        };
        PickupKind[] ks = PickupKind.values();
        for (int i = 0; i < ks.length; i++) {
            double col = i < 4 ? 0 : 1, rx = x + col * 580, ry = y + (i % 4) * 100;
            Assets.pickup(ks[i]).drawFit(g, rx, ry, 64, 64, time);
            Draw.text(g, ks[i].title.toUpperCase(), Theme.bold(18), World.colorOf(ks[i]), rx + 84, ry + 24, Draw.LEFT);
            Draw.paragraph(g, desc[i], Theme.medium(15), Theme.TEXT_2, rx + 84, ry + 46, 440, 18);
        }
    }

    private void credits(Graphics2D g, double x, double y, double w, double h) {
        double cx = x + w / 2;
        com.spaceshooterx.gfx.Sprite emblem = Assets.emblem(150, true);
        emblem.draw(g, emblem.frame(time), cx, y + 74, 0, 0.6);
        com.spaceshooterx.gfx.Sprite word = Draw.glowText("SPACE SHOOTER X", Theme.display(34), Color.WHITE, Theme.CYAN, 10);
        word.draw(g, cx, y + 160);
        Draw.spaced(g, "A GAME BY", Theme.bold(14), Theme.TEXT_3, cx, y + 206, 4, Draw.CENTER);
        com.spaceshooterx.gfx.Sprite name = Draw.glowText("MUHAMMAD DANISH", Theme.display(30), Color.WHITE, Theme.MAGENTA, 10);
        name.draw(g, cx, y + 240);
        Draw.text(g, "Game design  ·  Programming  ·  Art  ·  Music and sound", Theme.semi(17), Theme.TEXT_2, cx, y + 280, Draw.CENTER);
        // contact buttons sit at CONTACT_Y (added in rebuild); each gets its address written underneath
        double bx = W / 2.0 - (CONTACT_W * 3 + CONTACT_GAP * 2) / 2, capY = CONTACT_Y + 46 + 22;
        String[] caps = { EMAIL, "linkedin.com/in/danish-119gb", "github.com/danish-119" };
        for (int i = 0; i < 3; i++) {
            Draw.text(g, caps[i], Theme.semi(14), Theme.CYAN, bx + i * (CONTACT_W + CONTACT_GAP) + CONTACT_W / 2, capY, Draw.CENTER);
        }
        Draw.divider(g, cx - 260, y + 386, 520, Theme.PANEL_EDGE);
        Draw.text(g, "Built in pure Java with no external libraries. Every ship, enemy and icon is an original SVG;",
            Theme.medium(15), Theme.TEXT_3, cx, y + 412, Draw.CENTER);
        Draw.text(g, "every sound effect and music track is synthesised by the game itself.", Theme.medium(15), Theme.TEXT_3, cx, y + 431, Draw.CENTER);
        Draw.text(g, "Fonts: Audiowide by Astigmatic, Rajdhani by Indian Type Foundry (SIL Open Font License 1.1)",
            Theme.medium(14), Theme.TEXT_3, cx, y + 454, Draw.CENTER);
    }

    private void bestiary(Graphics2D g, double x, double y) {
        EnemyKind[] ks = EnemyKind.values();
        for (int i = 0; i < ks.length; i++) {
            double col = i % 2, rx = x + col * 580, ry = y + (i / 2) * 106;
            Draw.well(g, rx, ry, 84, 84);
            Assets.enemy(ks[i]).drawFit(g, rx + 8, ry + 8, 68, 68, time);
            Draw.text(g, ks[i].title.toUpperCase(), Theme.bold(18), Theme.TEXT, rx + 100, ry + 24, Draw.LEFT);
            Draw.text(g, (int) ks[i].hp + " HP  ·  " + ks[i].score + " PTS", Theme.semi(13), Theme.RED, rx + 100, ry + 44, Draw.LEFT);
            Draw.paragraph(g, ks[i].description, Theme.medium(15), Theme.TEXT_2, rx + 100, ry + 66, 440, 18);
        }
    }
}
