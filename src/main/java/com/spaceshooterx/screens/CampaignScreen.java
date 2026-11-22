package com.spaceshooterx.screens;

import com.spaceshooterx.core.Difficulty;
import com.spaceshooterx.data.*;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.ui.Button;
import com.spaceshooterx.ui.Controls;
import com.spaceshooterx.ui.Widget;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

/** Sector map, sector intel and stage briefing. */
public final class CampaignScreen extends MenuScreen {
    private int sector;
    private int stage;
    private final SectorNode[] nodes = new SectorNode[5];
    private final StageRow[] rows = new StageRow[4];
    private final Button launch;

    public CampaignScreen(GameApp app, int focusStage) {
        super(app, "CAMPAIGN", "Liberate the five sectors");
        addBackButton();
        Profile p = app.profile();
        int start = focusStage >= 0 ? focusStage : p.nextStage();
        sector = start / Sector.STAGES;
        stage = start % Sector.STAGES;
        for (int i = 0; i < 5; i++) {
            nodes[i] = ui.add(new SectorNode(160 + i * 240 - 55, 118, 110, 128, i));
        }
        for (int i = 0; i < 4; i++) rows[i] = ui.add(new StageRow(640, 304 + i * 64, 600, 58, i));
        ui.add(new Controls.Choice(640, 572 - 2, 300, 50, "Difficulty", "warning",
            new String[] { "Cadet", "Pilot", "Veteran", "Ace" }, () -> app.settings().difficulty.ordinal(),
            v -> { app.settings().difficulty = Difficulty.values()[v]; app.settings().save(); },
            v -> Difficulty.values()[v].getColor()));
        Button hangar = ui.add(Button.of(950, 572, 120, 46, "HANGAR", "hangar", Button.Style.SECONDARY, () -> app.screens().go(new HangarScreen(app))));
        hangar.hint = "Change ship or weapon";
        launch = ui.add(new Button(1080, 572, 160, 46, "LAUNCH", "play", Button.Style.PRIMARY, this::launch));
        ui.setFocus(rows[stage]);
    }

    private int stageIndex() { return sector * Sector.STAGES + stage; }

    private boolean launch() {
        if (!app.profile().unlocked(stageIndex())) return false;
        app.screens().go(new LoadingScreen(app, StageDef.get(stageIndex())));
        return true;
    }

    @Override
    protected void tick(double dt, boolean handled) {
        launch.enabled = app.profile().unlocked(stageIndex());
        Widget f = ui.focus();
        if (f instanceof SectorNode n && app.profile().sectorUnlocked(Sector.values()[n.index]) && n.index != sector) {
            sector = n.index;
            stage = Math.min(stage, highestUnlockedStage());
        }
        if (f instanceof StageRow r) stage = r.index;
    }

    private int highestUnlockedStage() {
        int h = 0;
        for (int i = 0; i < 4; i++) if (app.profile().unlocked(sector * 4 + i)) h = i;
        return h;
    }

    @Override protected String[] footerHints() {
        return new String[] { "ARROWS", "Select", "ENTER", "Launch / Choose", "ESC", "Back" };
    }

    @Override
    protected void draw(Graphics2D g) {
        Profile p = app.profile();
        // route between sectors
        Path2D route = new Path2D.Double();
        for (int i = 0; i < 5; i++) {
            double x = nodes[i].cx(), y = 170 + (i % 2 == 0 ? 0 : 12);
            if (i == 0) route.moveTo(x, y); else route.curveTo(x - 120, y - 30, x - 120, y + 30, x, y);
        }
        g.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[] { 8, 10 }, (float) (18 - (time * 20) % 18)));
        g.setColor(Theme.a(Theme.CYAN, 0.35));
        g.draw(route);

        Sector s = Sector.values()[sector];
        // ---------- sector intel panel
        double px = 40, py = 284, pw = 580, ph = 356;
        Draw.panel(g, px, py, pw, ph, s.color);
        Draw.spaced(g, "SECTOR " + (sector + 1), Theme.bold(13), s.color, px + 24, py + 34, 3, Draw.LEFT);
        Draw.text(g, s.title.toUpperCase(), Theme.display(28), Theme.TEXT, px + 24, py + 68, Draw.LEFT);
        Draw.paragraph(g, s.blurb, Theme.medium(17), Theme.TEXT_2, px + 24, py + 96, 330, 22);
        // hazards
        double hy = py + 160;
        Draw.text(g, "HAZARDS", Theme.bold(12), Theme.TEXT_3, px + 24, hy, Draw.LEFT);
        double tx = px + 24;
        for (Hazard h : s.hazards) tx += Draw.tag(g, h.title.toUpperCase(), tx, hy + 20, s.color, 13, false) + 8;
        // roster
        Draw.text(g, "KNOWN HOSTILES", Theme.bold(12), Theme.TEXT_3, px + 24, hy + 62, Draw.LEFT);
        double rx = px + 24;
        for (EnemyKind k : s.roster) {
            Sprite sp = Assets.enemy(k);
            Draw.well(g, rx, hy + 72, 46, 46);
            sp.drawFit(g, rx + 4, hy + 76, 38, 38, time);
            rx += 52;
        }
        // boss card
        double bx = px + 380, by = py + 24;
        Draw.well(g, bx, by, 176, 200);
        softSpot(g, bx + 88, by + 92, 90, s.color, 0.25);
        Assets.boss(s.boss).drawFit(g, bx + 18, by + 14, 140, 140, time);
        Draw.text(g, "SECTOR BOSS", Theme.bold(11), Theme.TEXT_3, bx + 88, by + 168, Draw.CENTER);
        Draw.text(g, s.boss.title.toUpperCase(), Theme.bold(18), Theme.TEXT, bx + 88, by + 190, Draw.CENTER);
        // sector stars
        int ss = p.sectorStars(s);
        Assets.drawIcon(g, "star", px + 380, py + 240, 22, Theme.AMBER);
        Draw.text(g, ss + " / 12 stars", Theme.bold(18), Theme.TEXT, px + 410, py + 258, Draw.LEFT);
        Draw.bar(g, px + 380, py + 272, 176, 6, ss / 12.0, Theme.AMBER, Theme.ORANGE);

        // ---------- briefing header for the selected stage
        StageDef d = StageDef.get(stageIndex());
        Draw.text(g, "MISSION BRIEFING", Theme.bold(12), Theme.TEXT_3, 640, 290, Draw.LEFT);
        boolean ok = p.unlocked(d.index);
        String lock = ok ? "" : "  ·  LOCKED: clear " + StageDef.get(Math.max(0, d.index - 1)).code() + " first";
        Draw.text(g, d.code() + "  " + d.name.toUpperCase() + lock, Theme.bold(16), ok ? Theme.TEXT : Theme.RED, 1240, 290, Draw.RIGHT);
        // loadout reminder
        Draw.text(g, "Flying " + p.ship().title + " with " + p.weapon().title + "  ·  reward from "
            + String.format("%,d", (int) (d.clearReward() * app.settings().difficulty.rewards)) + " credits",
            Theme.medium(15), Theme.TEXT_3, 640, 640, Draw.LEFT);
    }

    // ------------------------------------------------------------------ widgets

    private final class SectorNode extends Widget {
        final int index;

        SectorNode(double x, double y, double w, double h, int index) {
            super(x, y, w, h);
            this.index = index;
            hint = Sector.values()[index].title;
        }

        @Override public boolean focusable() { return true; }

        @Override public boolean activate() {
            if (!app.profile().sectorUnlocked(Sector.values()[index])) return false;
            sector = index;
            stage = Math.min(stage, highestUnlockedStage());
            ui.setFocus(rows[stage]);
            return true;
        }

        @Override public void render(Graphics2D g) {
            Sector s = Sector.values()[index];
            boolean unlocked = app.profile().sectorUnlocked(s);
            boolean sel = index == sector;
            double cx = cx(), cy = 170 + (index % 2 == 0 ? 0 : 12);
            double pulse = 0.5 + 0.5 * Math.sin(time * 3 + index);
            if (sel) {
                softSpot(g, cx, cy, 90, s.color, 0.35);
                g.setStroke(Draw.stroke(2));
                g.setColor(Theme.a(s.color, 0.7 + 0.3 * pulse));
                double r = 52 + pulse * 3;
                g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
            }
            Sprite planet = Assets.planet(s.planet, 90);
            planet.drawAlpha(g, cx, cy, 0, 0, 1 + hoverAnim * 0.08, unlocked ? 1f : 0.35f);
            if (!unlocked) Assets.drawIcon(g, "lock", cx - 12, cy - 12, 24, Theme.TEXT_2);
            Draw.text(g, s.title.toUpperCase(), Theme.bold(15), sel ? Theme.TEXT : Theme.TEXT_2, cx, cy + 66, Draw.CENTER);
            if (unlocked) {
                Assets.drawIcon(g, "star", cx - 28, cy + 74, 14, Theme.AMBER);
                Draw.text(g, app.profile().sectorStars(s) + "/12", Theme.semi(14), Theme.TEXT_3, cx - 10, cy + 86, Draw.LEFT);
            }
            if (focused && focusAnim > 0.1) {
                g.setStroke(Draw.stroke(1.5));
                g.setColor(Theme.a(Color.WHITE, 0.6 * focusAnim));
                g.draw(new Ellipse2D.Double(cx - 60, cy - 60, 120, 120));
            }
        }
    }

    private final class StageRow extends Widget {
        final int index;

        StageRow(double x, double y, double w, double h, int index) {
            super(x, y, w, h);
            this.index = index;
        }

        @Override public boolean focusable() { return true; }

        @Override public boolean activate() {
            stage = index;
            return launch();
        }

        @Override public void render(Graphics2D g) {
            Profile p = app.profile();
            StageDef d = StageDef.get(sector * 4 + index);
            boolean unlocked = p.unlocked(d.index);
            boolean sel = index == stage;
            double hv = Math.max(hoverAnim, sel ? 1 : 0);
            Draw.panel(g, x, y, w, h, sel ? Sector.values()[sector].color : null, 0.75 + 0.25 * hv);
            if (sel) {
                g.setColor(Theme.a(Sector.values()[sector].color, 0.08));
                g.fill(Draw.chamfer(x, y, w, h, 10));
            }
            Draw.textMid(g, d.code(), Theme.display(20), unlocked ? Sector.values()[sector].color : Theme.TEXT_3, x + 22, cy(), Draw.LEFT);
            Draw.text(g, d.name.toUpperCase(), Theme.bold(19), unlocked ? Theme.TEXT : Theme.TEXT_3, x + 84, cy() - 2, Draw.LEFT);
            String obj = d.boss ? "BOSS: " + d.sector.boss.title + "  ·  " + d.objectiveText() : d.objectiveText();
            Draw.text(g, unlocked ? obj : "Locked", Theme.medium(14), Theme.TEXT_3, x + 84, cy() + 17, Draw.LEFT);
            if (d.boss) Assets.drawIcon(g, "skull", x + w - 150, cy() - 11, 22, unlocked ? Theme.RED : Theme.TEXT_3);
            if (unlocked) Draw.stars(g, x + w - 60, cy() - 11, 22, p.stars(d.index));
            else Assets.drawIcon(g, "lock", x + w - 70, cy() - 10, 20, Theme.TEXT_3);
        }
    }
}
