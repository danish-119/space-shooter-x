package com.spaceshooterx.game;

import com.spaceshooterx.core.Difficulty;
import com.spaceshooterx.data.*;
import com.spaceshooterx.save.Profile;

import java.util.ArrayList;
import java.util.List;

/**
 * Settles a finished mission: works out stars and rewards, writes statistics to the profile and unlocks
 * achievements. The results screen only displays what this computes.
 */
public final class RunResult {
    public record Line(String label, int amount) { }

    public final World.Mode mode;
    public final StageDef stage;
    public final boolean victory;
    public final boolean[] stars = new boolean[3];
    public final int newStars;
    public final boolean firstClear;
    public final List<Line> credits = new ArrayList<>();
    public final int totalCredits;
    public final long xp;
    public final int levelBefore, levelAfter;
    public final long xpIntoBefore, xpIntoAfter;
    public final boolean newHighScore;
    public final int leaderboardRank;
    public final List<Achievement> achievements;
    public final RunStats stats;
    public final double hullFrac;
    public final String objectiveText;

    private RunResult(World w, Profile p) {
        this.mode = w.mode;
        this.stage = w.stage;
        this.victory = w.victory();
        this.stats = w.stats;
        this.hullFrac = w.player.alive ? w.player.hullFrac() : 0;
        Difficulty diff = w.difficulty;

        // ---------- stars
        boolean objective = false;
        if (mode == World.Mode.CAMPAIGN) {
            objective = objectiveMet(w);
            stars[0] = victory;
            stars[1] = victory && hullFrac >= 0.5;
            stars[2] = victory && objective;
            objectiveText = stage.objectiveText();
        } else {
            objectiveText = "Survive as long as you can";
        }
        int earned = (stars[0] ? 1 : 0) + (stars[1] ? 1 : 0) + (stars[2] ? 1 : 0);
        firstClear = mode == World.Mode.CAMPAIGN && victory && !p.cleared(stage.index);

        // ---------- credits
        credits.add(new Line("Credits collected", stats.credits));
        if (mode == World.Mode.CAMPAIGN && victory) {
            credits.add(new Line("Mission reward", (int) Math.round(stage.clearReward() * diff.rewards)));
            if (firstClear) credits.add(new Line("First clear bonus", (int) Math.round(stage.clearReward() * 0.5 * diff.rewards)));
        }
        if (mode == World.Mode.SURVIVAL) credits.add(new Line("Waves survived x 40", Math.max(0, stats.wave - 1) * 40));
        int starsBefore = mode == World.Mode.CAMPAIGN ? p.stars(stage.index) : 0;
        newStars = victory ? Math.max(0, earned - starsBefore) : 0;
        if (newStars > 0) credits.add(new Line("New stars x " + newStars, newStars * 150));
        int total = 0;
        for (Line l : credits) total += l.amount;
        totalCredits = total;

        // ---------- experience
        long gainedXp = stats.score / 20 + stats.kills * 2L;
        if (mode == World.Mode.CAMPAIGN) gainedXp += victory ? 180 + stage.index * 35L : 40;
        else gainedXp += stats.wave * 25L;
        xp = Math.round(gainedXp * (0.85 + 0.15 * diff.rewards));
        levelBefore = p.level();
        xpIntoBefore = p.xpIntoLevel();

        // ---------- apply to profile
        p.earn(totalCredits);
        p.addXp(xp);
        levelAfter = p.level();
        xpIntoAfter = p.xpIntoLevel();
        if (mode == World.Mode.CAMPAIGN && victory) p.recordClear(stage.index, earned);
        newHighScore = stats.score > p.stat(Profile.HIGH_SCORE);
        p.maxStat(Profile.HIGH_SCORE, stats.score);
        p.addStat(Profile.KILLS, stats.kills);
        p.addStat(Profile.ASTEROIDS, stats.asteroids);
        p.addStat(Profile.BOMBS, stats.bombsUsed);
        p.addStat(Profile.SHOTS, stats.shots);
        p.addStat(Profile.HITS, stats.hits);
        p.addStat(Profile.PICKUPS, stats.pickups);
        p.addStat(Profile.ABILITIES, stats.abilities);
        p.addStat(Profile.PLAY_SECONDS, Math.round(stats.time));
        p.addStat(Profile.RUNS, 1);
        p.maxStat(Profile.BEST_CHAIN, stats.bestChain);
        p.maxStat(Profile.BEST_MULTIPLIER, stats.bestMultiplier);
        if (!w.player.alive) p.addStat(Profile.DEATHS, 1);
        if (w.loadout.skin != Skin.STANDARD) p.addStat(Profile.SKIN_FLIGHTS, 1);
        if (mode == World.Mode.CAMPAIGN && victory) {
            p.addStat(Profile.STAGES_CLEARED, 1);
            if (stats.hullDamage <= 0) p.addStat(Profile.FLAWLESS, 1);
            if (hullFrac < 0.1) p.addStat(Profile.CLOSE_CALLS, 1);
            if (diff == Difficulty.ACE) p.addStat(Profile.ACE_CLEARS, 1);
        }
        for (BossKind b : w.bossesDefeated) p.addStat("boss." + b.name(), 1);
        if (mode == World.Mode.SURVIVAL) {
            p.maxStat(Profile.SURVIVAL_BEST_WAVE, stats.wave);
            leaderboardRank = p.submitScore(stats.score, stats.wave, w.loadout.ship);
        } else {
            leaderboardRank = -1;
        }
        achievements = p.checkAchievements();
        p.save();
    }

    public static RunResult settle(World w, Profile p) { return new RunResult(w, p); }

    public int starCount() { return (stars[0] ? 1 : 0) + (stars[1] ? 1 : 0) + (stars[2] ? 1 : 0); }

    /** Whether the stage's own objective (third star) is currently satisfied. */
    public static boolean objectiveMet(World w) {
        if (w.stage == null) return false;
        RunStats s = w.stats;
        int v = w.stage.objectiveValue;
        return switch (w.stage.objective) {
            case KILL_PERCENT -> s.killPercent() * 100 >= v;
            case NO_HULL_DAMAGE -> s.hullDamage <= 0;
            case COMBO_CHAIN -> s.bestChain >= v;
            case COLLECT_CREDITS -> s.credits >= v;
            case ASTEROIDS -> s.asteroids >= v;
            case NO_BOMBS -> s.bombsUsed == 0;
            case BOSS_TIME -> s.bossKilled && s.bossTime <= v;
            case HULL_ABOVE -> w.player.alive && w.player.hullFrac() * 100 >= v;
        };
    }

    /** Short live progress text for the HUD and pause menu. */
    public static String objectiveProgress(World w) {
        if (w.stage == null) return "Wave " + w.stats.wave;
        RunStats s = w.stats;
        int v = w.stage.objectiveValue;
        return switch (w.stage.objective) {
            case KILL_PERCENT -> Math.round(s.killPercent() * 100) + "% / " + v + "%";
            case NO_HULL_DAMAGE -> s.hullDamage <= 0 ? "Intact" : "Failed";
            case COMBO_CHAIN -> Math.min(s.bestChain, v) + " / " + v;
            case COLLECT_CREDITS -> Math.min(s.credits, v) + " / " + v;
            case ASTEROIDS -> Math.min(s.asteroids, v) + " / " + v;
            case NO_BOMBS -> s.bombsUsed == 0 ? "No bombs used" : "Failed";
            case BOSS_TIME -> s.bossKilled ? (s.bossTime <= v ? "Done" : "Failed") : Math.round(s.bossTime) + "s / " + v + "s";
            case HULL_ABOVE -> Math.round(w.player.hullFrac() * 100) + "% / " + v + "%";
        };
    }
}
