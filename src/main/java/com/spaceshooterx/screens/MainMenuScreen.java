package com.spaceshooterx.screens;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.*;
import com.spaceshooterx.effects.ParticleSystem;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.ui.Button;

import java.awt.*;

/** The title / hub screen. */
public final class MainMenuScreen extends MenuScreen {
    private final ParticleSystem fx = new ParticleSystem(300);
    private final Sprite hero;
    private final ShipType ship;
    private final Button campaign, survival, shop;

    public MainMenuScreen(GameApp app) {
        super(app, null, null);
        Profile p = app.profile();
        ship = p.ship();
        hero = Assets.ship(ship, p.skin(ship), 260);
        double x = 54, y = 238, w = 400, h = 54, gap = 4;
        int next = p.nextStage();
        StageDef ns = StageDef.get(next);
        campaign = ui.add(Button.of(x, y, w, h, "CAMPAIGN", "campaign", Button.Style.MENU,
            () -> app.screens().go(new CampaignScreen(app, -1))));
        campaign.sub = p.cleared(StageDef.COUNT - 1) ? "All sectors liberated" : "Continue  " + ns.code() + "  " + ns.name;
        survival = ui.add(Button.of(x, y += h + gap, w, h, "SURVIVAL", "survival", Button.Style.MENU,
            () -> app.screens().go(new LoadingScreen(app, null))));
        survival.enabled = p.survivalUnlocked();
        survival.sub = p.survivalUnlocked() ? "Best wave " + p.stat(Profile.SURVIVAL_BEST_WAVE) + "  ·  endless waves" : "Clear sector 1 to unlock";
        Button hangar = ui.add(Button.of(x, y += h + gap, w, h, "HANGAR", "hangar", Button.Style.MENU, () -> app.screens().go(new HangarScreen(app))));
        hangar.sub = ship.title + "  ·  " + p.weapon().title;
        shop = ui.add(Button.of(x, y += h + gap, w, h, "SHOP", "shop", Button.Style.MENU, () -> app.screens().go(new ShopScreen(app, 0))));
        shop.sub = "Ships, weapons, systems and skins";
        if (ShopScreen.affordableCount(p) > 0) shop.badge = ShopScreen.affordableCount(p) + " AFFORDABLE";
        Button ach = ui.add(Button.of(x, y += h + gap, w, h, "ACHIEVEMENTS", "trophy", Button.Style.MENU, () -> app.screens().go(new AchievementsScreen(app))));
        ach.sub = p.achievementCount() + " / " + Achievement.values().length + " unlocked";
        Button rec = ui.add(Button.of(x, y += h + gap, w, h, "RECORDS", "stats", Button.Style.MENU, () -> app.screens().go(new RecordsScreen(app))));
        rec.sub = "High scores and statistics";
        // compact row: manual, settings, quit
        double sy = y + h + 16, bw = 128;
        ui.add(Button.of(x, sy, bw, 44, "MANUAL", "help", Button.Style.SECONDARY, () -> app.screens().go(new ManualScreen(app))));
        ui.add(Button.of(x + bw + 8, sy, bw, 44, "SETTINGS", "settings", Button.Style.SECONDARY, () -> app.screens().go(new SettingsScreen(app, false))));
        ui.add(Button.of(x + (bw + 8) * 2, sy, bw, 44, "QUIT", "quit", Button.Style.SECONDARY, () ->
            app.screens().push(Dialog.confirm(app, "Leave the fleet?", "Quit Space Shooter X\nYour progress is saved automatically.", "quit",
                Theme.RED, "Quit", app::quit))));
        ui.setFocus(campaign);
        fx.setQuality(app.settings().quality);
    }

    @Override protected void back() {
        app.screens().push(Dialog.confirm(app, "Leave the fleet?", "Quit Space Shooter X\nYour progress is saved automatically.", "quit",
            Theme.RED, "Quit", app::quit));
    }

    @Override
    protected void tick(double dt, boolean handled) {
        fx.update(dt);
        double hx = 900, hy = 370 + Math.sin(time * 1.3) * 10;
        Color glow = app.profile().skin(ship).glow(ship);
        for (int s = -1; s <= 1; s += 2) {
            fx.spawn(ParticleSystem.GLOW, hx + s * 36 + (Math.random() - 0.5) * 8, hy + 110, (Math.random() - 0.5) * 20, 260 + Math.random() * 120,
                0.35, 18, 2, 1, glow);
        }
    }

    @Override protected String[] footerHints() {
        return new String[] { "ARROWS", "Navigate", "ENTER", "Select", "F11", "Fullscreen" };
    }

    private static java.awt.image.BufferedImage scrim;

    /** Dark gradient behind the logo and menu column so the text stays readable over the bright nebula. */
    private static synchronized java.awt.image.BufferedImage scrim() {
        if (scrim == null) {
            scrim = com.spaceshooterx.gfx.Images.translucent(360, 90);
            Graphics2D sg = scrim.createGraphics();
            sg.setPaint(new LinearGradientPaint(0, 0, 360, 0, new float[] { 0f, 0.55f, 1f },
                new Color[] { Theme.a(Theme.BG, 0.86), Theme.a(Theme.BG, 0.62), Theme.a(Theme.BG, 0) }));
            sg.fillRect(0, 0, 360, 90);
            sg.dispose();
        }
        return scrim;
    }

    @Override
    protected void draw(Graphics2D g) {
        g.drawImage(scrim(), 0, 0, 720, GameConfig.HEIGHT, null);
        double r0 = reveal(0);
        // logo lockup
        Sprite emblem = Assets.emblem(150, true);
        double lx = 54 - (1 - r0) * 60;
        emblem.draw(g, emblem.frame(time), lx + 70, 118, 0, 0.82);
        Sprite word = Draw.glowText("SPACE SHOOTER", Theme.display(40), Color.WHITE, Theme.CYAN, 12);
        word.draw(g, lx + 150 + word.w / 2 - 12, 104);
        Sprite x = Draw.glowText("X", Theme.display(64), Theme.MAGENTA, Theme.MAGENTA, 16);
        x.draw(g, lx + 150 + word.w - 6 + x.w / 2 - 14, 112);
        Draw.spaced(g, GameConfig.SUBTITLE.toUpperCase(), Theme.bold(15), Theme.CYAN, lx + 150, 152, 6, Draw.LEFT);
        Draw.divider(g, 54, 206, 400, Theme.CYAN);

        // hero ship showcase
        double hx = 900, hy = 370 + Math.sin(time * 1.3) * 10;
        softSpot(g, hx, hy, 300, app.profile().skin(ship).glow(ship), 0.18);
        g.setStroke(Draw.stroke(1.5));
        for (int i = 0; i < 3; i++) {
            double rr = 170 + i * 46 + Math.sin(time * 0.8 + i) * 4;
            g.setColor(Theme.a(Theme.CYAN, 0.10 - i * 0.025));
            g.drawOval((int) (hx - rr), (int) (hy + 20 - rr * 0.32), (int) (rr * 2), (int) (rr * 0.64));
        }
        fx.render(g);
        double r1 = reveal(0.15);
        hero.drawAlpha(g, hx + (1 - r1) * 120, hy, 0, Math.sin(time * 0.9) * 0.04, 1, (float) r1);

        // ship plate
        Draw.text(g, ship.title.toUpperCase(), Theme.display(30), Theme.TEXT, hx, 590, Draw.CENTER);
        Draw.spaced(g, ship.role.toUpperCase(), Theme.bold(13), Theme.CYAN, hx, 614, 3, Draw.CENTER);
        double tw = Draw.tag(g, ship.ability.title.toUpperCase(), 0, -100, Theme.MAGENTA, 13, false);
        Draw.tag(g, ship.ability.title.toUpperCase(), hx - tw / 2, 642, Theme.MAGENTA, 13, false);

        // campaign progress card
        Profile p = app.profile();
        double cx = W - 36 - 300, cy = 110;
        Draw.panel(g, cx, cy, 300, 92, Theme.AMBER);
        Draw.text(g, "CAMPAIGN PROGRESS", Theme.bold(12), Theme.TEXT_3, cx + 18, cy + 26, Draw.LEFT);
        int stars = p.totalStars();
        Assets.drawIcon(g, "star", cx + 18, cy + 40, 26, Theme.AMBER);
        Draw.text(g, stars + " / " + (StageDef.COUNT * 3), Theme.bold(26), Theme.TEXT, cx + 52, cy + 62, Draw.LEFT);
        int cleared = 0;
        for (int i = 0; i < StageDef.COUNT; i++) if (p.cleared(i)) cleared++;
        Draw.text(g, cleared + " / " + StageDef.COUNT + " stages", Theme.semi(16), Theme.TEXT_2, cx + 282, cy + 62, Draw.RIGHT);
        Draw.bar(g, cx + 18, cy + 74, 264, 5, cleared / (double) StageDef.COUNT, Theme.AMBER, Theme.ORANGE);
    }
}
