package com.spaceshooterx.screens;

import com.spaceshooterx.data.BossKind;
import com.spaceshooterx.data.StageDef;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.save.Profile;

import java.awt.*;
import java.util.List;

/** Survival leaderboard and lifetime statistics. */
public final class RecordsScreen extends MenuScreen {
    public RecordsScreen(GameApp app) {
        super(app, "RECORDS", "Your pilot history");
        addBackButton();
        ui.setFocus(backButton);
    }

    @Override protected void tick(double dt, boolean handled) { }

    @Override protected String[] footerHints() { return new String[] { "ESC", "Back" }; }

    @Override
    protected void draw(Graphics2D g) {
        Profile p = app.profile();
        // ---------- leaderboard
        double x = 40, y = 120, w = 560, h = 520;
        Draw.panel(g, x, y, w, h, Theme.MAGENTA);
        Assets.drawIcon(g, "survival", x + 24, y + 22, 26, Theme.MAGENTA);
        Draw.text(g, "SURVIVAL LEADERBOARD", Theme.display(20), Theme.TEXT, x + 62, y + 44, Draw.LEFT);
        List<Profile.ScoreEntry> board = p.leaderboard();
        double ry = y + 86;
        Draw.text(g, "#", Theme.bold(12), Theme.TEXT_3, x + 30, ry, Draw.LEFT);
        Draw.text(g, "SCORE", Theme.bold(12), Theme.TEXT_3, x + 70, ry, Draw.LEFT);
        Draw.text(g, "WAVE", Theme.bold(12), Theme.TEXT_3, x + 280, ry, Draw.LEFT);
        Draw.text(g, "SHIP", Theme.bold(12), Theme.TEXT_3, x + 350, ry, Draw.LEFT);
        Draw.text(g, "DATE", Theme.bold(12), Theme.TEXT_3, x + w - 30, ry, Draw.RIGHT);
        ry += 14;
        if (board.isEmpty()) {
            Draw.text(g, p.survivalUnlocked() ? "No runs yet. Survival is waiting for you." : "Clear sector 1 of the campaign to unlock Survival.",
                Theme.medium(17), Theme.TEXT_3, x + w / 2, ry + 120, Draw.CENTER);
        }
        for (int i = 0; i < 10; i++) {
            double rowY = ry + i * 40;
            if (i % 2 == 0) {
                g.setColor(Theme.a(Color.WHITE, 0.03));
                g.fillRect((int) x + 16, (int) rowY, (int) w - 32, 40);
            }
            if (i >= board.size()) continue;
            Profile.ScoreEntry e = board.get(i);
            Color rc = i == 0 ? Theme.AMBER : (i == 1 ? new Color(0xC8D6F0) : (i == 2 ? new Color(0xE0A070) : Theme.TEXT_2));
            Draw.textMid(g, String.valueOf(i + 1), Theme.display(18), rc, x + 30, rowY + 20, Draw.LEFT);
            Draw.textMid(g, String.format("%,d", e.score()), Theme.bold(20), Theme.TEXT, x + 70, rowY + 20, Draw.LEFT);
            Draw.textMid(g, String.valueOf(e.wave()), Theme.bold(18), Theme.MAGENTA, x + 280, rowY + 20, Draw.LEFT);
            Draw.textMid(g, e.ship(), Theme.semi(16), Theme.TEXT_2, x + 350, rowY + 20, Draw.LEFT);
            Draw.textMid(g, e.date(), Theme.semi(15), Theme.TEXT_3, x + w - 30, rowY + 20, Draw.RIGHT);
        }
        // ---------- lifetime stats
        double sx = 630, sw = 614;
        Draw.panel(g, sx, y, sw, h, Theme.CYAN);
        Assets.drawIcon(g, "stats", sx + 24, y + 22, 26, Theme.CYAN);
        Draw.text(g, "LIFETIME STATISTICS", Theme.display(20), Theme.TEXT, sx + 62, y + 44, Draw.LEFT);
        long secs = p.stat(Profile.PLAY_SECONDS);
        long shots = p.stat(Profile.SHOTS), hits = p.stat(Profile.HITS);
        int bosses = 0;
        for (BossKind b : BossKind.values()) bosses += (int) p.stat("boss." + b.name());
        int cleared = 0;
        for (int i = 0; i < StageDef.COUNT; i++) if (p.cleared(i)) cleared++;
        String[][] rows = {
            { "Pilot level", String.valueOf(p.level()) },
            { "Time in the cockpit", String.format("%dh %02dm", secs / 3600, (secs / 60) % 60) },
            { "Missions flown", String.format("%,d", p.stat(Profile.RUNS)) },
            { "Stages cleared", cleared + " / " + StageDef.COUNT },
            { "Campaign stars", p.totalStars() + " / " + StageDef.COUNT * 3 },
            { "Enemies destroyed", String.format("%,d", p.stat(Profile.KILLS)) },
            { "Bosses defeated", String.valueOf(bosses) },
            { "Asteroids destroyed", String.format("%,d", p.stat(Profile.ASTEROIDS)) },
            { "Accuracy", shots == 0 ? "-" : Math.round(Math.min(1, hits / (double) shots) * 100) + "%" },
            { "Best combo chain", String.valueOf(p.stat(Profile.BEST_CHAIN)) },
            { "Highest multiplier", "x" + Math.max(1, p.stat(Profile.BEST_MULTIPLIER)) },
            { "Best mission score", String.format("%,d", p.stat(Profile.HIGH_SCORE)) },
            { "Credits earned", String.format("%,d", p.stat(Profile.CREDITS_EARNED)) },
            { "Nova bombs detonated", String.format("%,d", p.stat(Profile.BOMBS)) },
            { "Ships lost", String.format("%,d", p.stat(Profile.DEATHS)) },
        };
        double cy = y + 86;
        for (int i = 0; i < rows.length; i++) {
            double col = i < 8 ? 0 : 1;
            double rx = sx + 24 + col * 300, rowY = cy + (i % 8) * 50;
            Draw.text(g, rows[i][0].toUpperCase(), Theme.bold(12), Theme.TEXT_3, rx, rowY + 10, Draw.LEFT);
            Draw.text(g, rows[i][1], Theme.bold(22), Theme.TEXT, rx, rowY + 36, Draw.LEFT);
        }
    }
}
