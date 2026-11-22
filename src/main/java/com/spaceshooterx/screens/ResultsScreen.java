package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.data.Achievement;
import com.spaceshooterx.data.StageDef;
import com.spaceshooterx.effects.ParticleSystem;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.game.RunResult;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.ui.Button;

import java.awt.*;

/** Mission debrief: stars, score, rewards, experience and unlocked achievements, revealed in sequence. */
public final class ResultsScreen extends MenuScreen {
    private final RunResult r;
    private final ParticleSystem fx = new ParticleSystem(500);
    private double clock;
    private boolean skipped;
    private int starsShown, linesShown;
    private boolean levelFxDone, achFxDone;
    private double shownScore;
    private final Color accent;
    private final String heading;

    // reveal timeline (seconds)
    private static final double T_STARS = 0.9, T_SCORE = 0.8, T_LINES = 2.3, T_XP = 3.4, T_DONE = 4.6;

    public ResultsScreen(GameApp app, RunResult r) {
        super(app, null, null);
        this.r = r;
        boolean survival = r.mode == World.Mode.SURVIVAL;
        accent = survival ? Theme.MAGENTA : (r.victory ? Theme.CYAN : Theme.RED);
        heading = survival ? "SURVIVAL OVER" : (r.victory ? "MISSION COMPLETE" : "MISSION FAILED");
        double by = 610, bw = 220, gap = 14;
        double x = 640 - (bw * 4 + gap * 3) / 2;
        if (!survival && r.victory && r.stage.index + 1 < StageDef.COUNT) {
            Button next = ui.add(Button.of(x, by, bw, 52, "NEXT MISSION", "play", Button.Style.PRIMARY,
                () -> app.screens().go(new LoadingScreen(app, StageDef.get(r.stage.index + 1)))));
            ui.setFocus(next);
        } else {
            Button retry = ui.add(Button.of(x, by, bw, 52, survival ? "PLAY AGAIN" : "RETRY", "restart", Button.Style.PRIMARY,
                () -> app.screens().go(new LoadingScreen(app, survival ? null : r.stage))));
            ui.setFocus(retry);
        }
        if (!survival && r.victory) {
            ui.add(Button.of(x + (bw + gap), by, bw, 52, "REPLAY", "restart", Button.Style.SECONDARY, () -> app.screens().go(new LoadingScreen(app, r.stage))));
        } else {
            ui.add(Button.of(x + (bw + gap), by, bw, 52, "SHOP", "shop", Button.Style.SECONDARY, () -> app.screens().go(new ShopScreen(app, 2))));
        }
        ui.add(Button.of(x + (bw + gap) * 2, by, bw, 52, "HANGAR", "hangar", Button.Style.SECONDARY, () -> app.screens().go(new HangarScreen(app))));
        ui.add(Button.of(x + (bw + gap) * 3, by, bw, 52, survival ? "MAIN MENU" : "SECTOR MAP", survival ? "back" : "campaign", Button.Style.SECONDARY,
            () -> app.screens().go(survival ? new MainMenuScreen(app) : new CampaignScreen(app, Math.min(StageDef.COUNT - 1, r.stage.index + (r.victory ? 1 : 0))))));
        fx.setQuality(app.settings().quality);
        for (Achievement a : r.achievements) {
            app.screens().toast("ACHIEVEMENT UNLOCKED  +" + String.format("%,d", a.reward) + " CR", a.title, a.icon, Theme.AMBER);
        }
    }

    @Override public Music music() { return r.victory || r.mode == World.Mode.SURVIVAL ? Music.MENU : Music.MENU; }

    @Override protected void back() {
        app.screens().go(r.mode == World.Mode.SURVIVAL ? new MainMenuScreen(app) : new CampaignScreen(app, r.stage.index));
    }

    @Override
    protected void tick(double dt, boolean handled) {
        fx.update(dt);
        if (!skipped && focused && (app.input().confirm() || app.input().clicked()) && clock < T_DONE) {
            skipped = true;
            clock = T_DONE;
            app.input().consume();
        }
        clock += dt;
        // stars
        int want = (int) Math.min(3, Math.max(0, Math.floor((clock - T_STARS) / 0.45) + 1));
        if (r.mode == World.Mode.CAMPAIGN) {
            while (starsShown < want) {
                if (r.stars[starsShown]) {
                    SoundManager.play(Sfx.STAR, 0, 1, 1 + starsShown * 0.12);
                    fx.sparkle(220 + starsShown * 92, 250, Theme.AMBER, 26);
                    fx.shockwave(220 + starsShown * 92, 250, 70, Theme.AMBER, 0.4);
                }
                starsShown++;
            }
        }
        // score count-up
        double sp = Ease.outCubic((clock - T_SCORE) / 1.4);
        double before = shownScore;
        shownScore = r.stats.score * Math.max(0, sp);
        if ((long) (shownScore / Math.max(1, r.stats.score / 12.0)) != (long) (before / Math.max(1, r.stats.score / 12.0)) && sp < 1) SoundManager.play(Sfx.TICK);
        // reward lines
        int lines = (int) Math.min(r.credits.size(), Math.max(0, Math.floor((clock - T_LINES) / 0.22) + 1));
        while (linesShown < lines) {
            linesShown++;
            SoundManager.play(Sfx.PICKUP_CREDIT, 0, 1, 0.9 + linesShown * 0.06);
        }
        if (!levelFxDone && clock > T_XP + 0.9) {
            levelFxDone = true;
            if (r.levelAfter > r.levelBefore) {
                SoundManager.play(Sfx.LEVEL_UP);
                fx.shockwave(1030, 400, 160, Theme.VIOLET, 0.6);
                fx.sparkle(1030, 400, Theme.VIOLET, 50);
            }
        }
        if (!achFxDone && clock > T_DONE && !r.achievements.isEmpty()) {
            achFxDone = true;
            SoundManager.play(Sfx.ACHIEVEMENT);
        }
    }

    @Override protected void renderChips(Graphics2D g) { }

    @Override protected String[] footerHints() {
        return clock < T_DONE ? new String[] { "ENTER", "Skip" } : new String[] { "ARROWS", "Choose", "ENTER", "Confirm" };
    }

    @Override
    protected void draw(Graphics2D g) {
        double a0 = Ease.outCubic(clock / 0.5);
        Sprite title = Draw.glowText(heading, Theme.display(46), Color.WHITE, accent, 14);
        title.drawAlpha(g, 640, 76, 0, 0, 0.9 + 0.1 * a0, (float) a0);
        String sub = r.mode == World.Mode.CAMPAIGN ? r.stage.code() + "  ·  " + r.stage.name.toUpperCase() + "  ·  " + app.settings().difficulty.getLabel().toUpperCase()
            : "REACHED WAVE " + r.stats.wave;
        Draw.spaced(g, sub, Theme.bold(15), accent, 640, 118, 3, Draw.CENTER);

        // ---------- left: stars / survival summary
        double lx = 40, ly = 150, lw = 380, lh = 430;
        Draw.panel(g, lx, ly, lw, lh, accent);
        if (r.mode == World.Mode.CAMPAIGN) {
            for (int i = 0; i < 3; i++) {
                double cx = 220 + (i - 1) * 92, cy = 250;
                double p = i < starsShown ? Ease.outBack(Math.min(1, (clock - T_STARS - i * 0.45) / 0.4 + (skipped ? 1 : 0))) : 0;
                Assets.drawIcon(g, "star_empty", cx - 34, cy - 34, 68, Theme.a(Theme.TEXT_3, 0.6));
                if (r.stars[i] && p > 0) {
                    double s = 68 * (0.3 + 0.7 * p);
                    Assets.drawIcon(g, "star", cx - s / 2, cy - s / 2, (int) s, Theme.AMBER);
                }
            }
            String[] req = { "Clear the mission", "Finish with at least 50% hull", r.objectiveText };
            for (int i = 0; i < 3; i++) {
                double ry = 334 + i * 44;
                boolean ok = r.stars[i];
                boolean shown = i < starsShown;
                Assets.drawIcon(g, shown ? (ok ? "check" : "close") : "star_empty", lx + 24, ry - 15, 20,
                    shown ? (ok ? Theme.GREEN : Theme.RED) : Theme.TEXT_3);
                Draw.text(g, req[i], Theme.semi(17), shown && ok ? Theme.TEXT : Theme.TEXT_2, lx + 54, ry, Draw.LEFT);
            }
            if (r.newStars > 0 && starsShown >= 3) Draw.tag(g, "+" + r.newStars + " NEW STAR" + (r.newStars > 1 ? "S" : ""), lx + 24, ly + lh - 36, Theme.AMBER, 14, true);
            if (r.firstClear) Draw.tag(g, "FIRST CLEAR", lx + lw - 140, ly + lh - 36, Theme.CYAN, 14, false);
        } else {
            Draw.text(g, "WAVE", Theme.bold(14), Theme.TEXT_3, lx + lw / 2, ly + 60, Draw.CENTER);
            Draw.text(g, String.valueOf(r.stats.wave), Theme.display(96), Theme.MAGENTA, lx + lw / 2, ly + 170, Draw.CENTER);
            String rank = r.leaderboardRank >= 0 ? "#" + (r.leaderboardRank + 1) + " ON THE LEADERBOARD" : "Not in the top 10";
            Draw.text(g, rank, Theme.bold(18), r.leaderboardRank == 0 ? Theme.AMBER : Theme.TEXT, lx + lw / 2, ly + 230, Draw.CENTER);
            Draw.text(g, "Best: wave " + app.profile().stat(Profile.SURVIVAL_BEST_WAVE), Theme.semi(16), Theme.TEXT_3, lx + lw / 2, ly + 260, Draw.CENTER);
        }

        // ---------- centre: score and stats
        double cx = 440, cw = 400;
        Draw.panel(g, cx, ly, cw, lh, null);
        Draw.text(g, "FINAL SCORE", Theme.bold(13), Theme.TEXT_3, cx + cw / 2, ly + 40, Draw.CENTER);
        Draw.text(g, String.format("%,d", Math.round(shownScore)), Theme.display(44), Theme.TEXT, cx + cw / 2, ly + 96, Draw.CENTER);
        if (r.newHighScore && clock > T_SCORE + 1.4) Draw.tag(g, "NEW HIGH SCORE", cx + cw / 2 - 70, ly + 124, Theme.MAGENTA, 13, true);
        var st = r.stats;
        String[][] rows = {
            { "Enemies destroyed", st.kills + (st.spawned > 0 ? "  (" + Math.round(st.killPercent() * 100) + "%)" : "") },
            { "Accuracy", Math.round(st.accuracy() * 100) + "%" },
            { "Best combo chain", st.bestChain + "  ·  x" + st.bestMultiplier },
            { "Hull remaining", Math.round(r.hullFrac * 100) + "%" },
            { "Asteroids destroyed", String.valueOf(st.asteroids) },
            { "Flight time", String.format("%d:%02d", (int) st.time / 60, (int) st.time % 60) },
        };
        double ry = ly + 172;
        for (int i = 0; i < rows.length; i++) {
            double a = Ease.outCubic((clock - T_SCORE - 0.15 * i) / 0.4);
            if (a <= 0) continue;
            Composite c = g.getComposite();
            g.setComposite(Sprite.Alpha.get(a));
            Draw.text(g, rows[i][0], Theme.semi(17), Theme.TEXT_2, cx + 26 + (1 - a) * 20, ry, Draw.LEFT);
            Draw.text(g, rows[i][1], Theme.bold(18), Theme.TEXT, cx + cw - 26, ry, Draw.RIGHT);
            g.setComposite(c);
            ry += 40;
        }

        // ---------- right: rewards and experience
        double rx = 860, rw = 380;
        Draw.panel(g, rx, ly, rw, lh, Theme.AMBER);
        Draw.text(g, "REWARDS", Theme.bold(13), Theme.TEXT_3, rx + 24, ly + 36, Draw.LEFT);
        double yy = ly + 70;
        int running = 0;
        for (int i = 0; i < linesShown; i++) {
            RunResult.Line l = r.credits.get(i);
            running += l.amount();
            Draw.text(g, l.label(), Theme.semi(16), Theme.TEXT_2, rx + 24, yy, Draw.LEFT);
            Draw.credits(g, l.amount(), rx + rw - 24, yy - 6, 16, Draw.RIGHT, Theme.AMBER);
            yy += 30;
        }
        Draw.divider(g, rx + 20, ly + 214, rw - 40, Theme.AMBER);
        Draw.text(g, "TOTAL", Theme.bold(14), Theme.TEXT_3, rx + 24, ly + 248, Draw.LEFT);
        Draw.credits(g, linesShown >= r.credits.size() ? r.totalCredits : running, rx + rw - 24, ly + 242, 26, Draw.RIGHT, Theme.AMBER);
        // XP bar (animates from the old level progress to the new one, flashing on level up)
        double xp = Ease.inOutCubic((clock - T_XP) / 0.9);
        Draw.text(g, "EXPERIENCE  +" + String.format("%,d", r.xp), Theme.bold(14), Theme.VIOLET, rx + 24, ly + 296, Draw.LEFT);
        boolean leveled = r.levelAfter > r.levelBefore;
        double startF = r.xpIntoBefore / (double) Profile.xpForLevel(r.levelBefore);
        double endF = r.xpIntoAfter / (double) Profile.xpForLevel(r.levelAfter);
        double f;
        int lvlShown;
        if (!leveled) { f = startF + (endF - startF) * Math.max(0, xp); lvlShown = r.levelBefore; }
        else if (xp < 0.5) { f = startF + (1 - startF) * Math.max(0, xp * 2); lvlShown = r.levelBefore; }
        else { f = endF * (xp - 0.5) * 2; lvlShown = r.levelAfter; }
        Draw.bar(g, rx + 24, ly + 312, rw - 110, 12, f, Theme.VIOLET, Theme.MAGENTA);
        Draw.text(g, "LV " + lvlShown, Theme.display(18), Theme.TEXT, rx + rw - 24, ly + 326, Draw.RIGHT);
        if (leveled && clock > T_XP + 0.9) {
            Draw.tag(g, "LEVEL UP!  +" + String.format("%,d", Profile.levelUpBonus(r.levelAfter)) + " CR", rx + 24, ly + 354, Theme.VIOLET, 14, true);
        }
        if (clock > T_DONE && !r.achievements.isEmpty()) {
            double ay = ly + 390;
            Assets.drawIcon(g, "trophy", rx + 24, ay - 14, 18, Theme.AMBER);
            Draw.text(g, r.achievements.size() + " achievement" + (r.achievements.size() > 1 ? "s" : "") + " unlocked: " + r.achievements.get(0).title,
                Theme.semi(15), Theme.AMBER, rx + 50, ay, Draw.LEFT);
        }
        fx.render(g);
    }
}
