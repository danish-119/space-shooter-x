package com.spaceshooterx.game;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.*;
import com.spaceshooterx.entities.Enemy;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Builds and runs the wave script. Campaign stages are generated deterministically from their definition
 * (so a stage always plays the same and can be learned); Survival generates endlessly escalating waves.
 */
public final class WaveDirector {
    private static final int W = GameConfig.WIDTH;

    private record Spawn(double at, Runnable action) { }

    private final World w;
    private final Random rnd;
    private final List<List<Group>> script = new ArrayList<>();
    private final List<Integer> hazardWaves = new ArrayList<>();
    private final List<Spawn> queue = new ArrayList<>();
    private int next;
    private double sinceWave = 99;
    private double clock;
    private boolean finished;
    private double hazardTimer;
    private double hazardEnd = -1;
    private double trickle;
    private double breakTimer;

    private record Group(EnemyKind kind, String formation, int count) { }

    public WaveDirector(World w) {
        this.w = w;
        if (w.mode == World.Mode.CAMPAIGN) {
            rnd = new Random(1000 + w.stage.index * 7919L);
            buildCampaign();
        } else {
            rnd = new Random();
        }
    }

    public int wavesTotal() { return script.size(); }

    public int waveIndex() { return next; }

    public boolean finished() { return finished; }

    public boolean hazardActive() { return clock < hazardEnd; }

    // ------------------------------------------------------------------ script building

    private static double threat(EnemyKind k) {
        return switch (k) {
            case SCOUT -> 1; case DART -> 1.5; case RAIDER -> 2; case MINELAYER -> 3; case LANCER -> 3;
            case WARDEN -> 3.5; case GUNSHIP -> 4; case CARRIER -> 6;
        };
    }

    private void buildCampaign() {
        StageDef s = w.stage;
        int sector = s.sector.ordinal();
        List<EnemyKind> roster = s.sector.roster;
        for (int i = 0; i < s.waves; i++) {
            double progress = i / (double) Math.max(1, s.waves - 1);
            double budget = 5 + progress * 7 + sector * 2.5 + s.stageInSector * 1.5;
            if (s.boss) budget *= 0.7;
            script.add(composeWave(roster, budget, progress, i));
        }
        if (!s.boss) {
            hazardWaves.add(Math.min(s.waves - 1, 2));
            hazardWaves.add(Math.max(3, s.waves / 2 + 1));
            if (s.waves > 12) hazardWaves.add(s.waves - 3);
        } else {
            hazardWaves.add(1);
        }
    }

    private List<Group> composeWave(List<EnemyKind> roster, double budget, double progress, int index) {
        List<Group> groups = new ArrayList<>();
        int maxGroups = progress > 0.4 ? 2 : 1;
        int guard = 0;
        while (budget > 0.9 && groups.size() < maxGroups && guard++ < 20) {
            // heavier ships unlock as the stage progresses; the first waves teach the basics
            List<EnemyKind> pool = new ArrayList<>();
            for (EnemyKind k : roster) {
                double th = threat(k);
                if (th > 2 + progress * 6 + w.sectorIndex()) continue;
                if (th <= budget + 1) pool.add(k);
            }
            if (pool.isEmpty()) pool.add(roster.get(0));
            EnemyKind k = pool.get(rnd.nextInt(pool.size()));
            if (index == 0) k = roster.get(0);
            String formation = formationFor(k);
            int count = countFor(k, formation, budget);
            groups.add(new Group(k, formation, count));
            budget -= threat(k) * count;
        }
        return groups;
    }

    private String formationFor(EnemyKind k) {
        return switch (k) {
            case SCOUT -> new String[] { "V", "SWEEP", "LINE", "SWEEP2" }[rnd.nextInt(4)];
            case RAIDER -> "LINE";
            case GUNSHIP, CARRIER -> "SINGLE";
            case DART -> "SCATTER";
            case MINELAYER -> "CROSS";
            case LANCER -> "PAIR";
            case WARDEN -> "ESCORT";
        };
    }

    private int countFor(EnemyKind k, String f, double budget) {
        int fit = (int) Math.max(1, Math.floor(budget / threat(k)));
        return switch (f) {
            case "V" -> Math.min(7, Math.max(5, fit));
            case "SWEEP", "SWEEP2" -> Math.min(8, Math.max(5, fit));
            case "LINE" -> k == EnemyKind.SCOUT ? Math.min(7, Math.max(4, fit)) : Math.min(4, Math.max(2, fit));
            case "SCATTER" -> Math.min(5, Math.max(3, fit));
            case "CROSS" -> Math.min(2, fit);
            case "PAIR" -> Math.min(2, Math.max(1, fit));
            default -> 1;
        };
    }

    // ------------------------------------------------------------------ running

    public void update(double dt) {
        clock += dt;
        sinceWave += dt;
        for (int i = queue.size() - 1; i >= 0; i--) {
            if (queue.get(i).at <= clock) {
                Spawn s = queue.remove(i);
                s.action.run();
            }
        }
        updateHazards(dt);
        if (w.mode == World.Mode.CAMPAIGN) updateCampaign();
        else updateSurvival(dt);
    }

    private void updateCampaign() {
        if (finished) return;
        int alive = w.hostilesAlive();
        boolean ready = sinceWave > 3.2 && (alive <= 2 || sinceWave > 15) && queue.isEmpty();
        if (next == 0) ready = sinceWave > 0.5;
        if (ready && next < script.size()) {
            launch(script.get(next));
            if (hazardWaves.contains(next)) startHazardBurst();
            next++;
            sinceWave = 0;
            w.stats.wave = next;
        } else if (next >= script.size() && alive == 0 && queue.isEmpty() && sinceWave > 1.5) {
            finished = true;
        }
    }

    private boolean survivalBoss;

    private void updateSurvival(double dt) {
        if (w.boss != null) return; // boss fight in progress
        if (survivalBoss) { // boss just died
            survivalBoss = false;
            breakTimer = 3;
        }
        int alive = w.hostilesAlive();
        if (breakTimer > 0) {
            breakTimer -= dt;
            if (breakTimer <= 0) startSurvivalWave();
            return;
        }
        if (next == 0 || (alive == 0 && queue.isEmpty() && sinceWave > 2.5) || (sinceWave > 22 && alive <= 3)) {
            breakTimer = next == 0 ? 0.6 : 1.8;
        }
    }

    private void startSurvivalWave() {
        next++;
        w.stats.wave = next;
        sinceWave = 0;
        Sector sector = Sector.values()[((next - 1) / 5) % Sector.values().length];
        w.setSurvivalSector(sector, next);
        if (next % 5 == 0) {
            survivalBoss = true;
            w.banner("WAVE " + next, "BOSS INBOUND", Sector.values()[((next - 1) / 5) % 5].color);
            w.startBossWarning(sector.boss);
            return;
        }
        w.banner("WAVE " + next, sector.title.toUpperCase(), sector.color);
        double budget = 5 + next * 1.7;
        List<EnemyKind> roster = sector.roster;
        launch(composeWave(roster, budget, Math.min(1, next / 15.0), next == 1 ? 0 : 1));
        if (next % 3 == 0) startHazardBurst();
    }

    private void launch(List<Group> wave) {
        double delay = 0;
        for (Group g : wave) {
            spawnGroup(g, delay);
            delay += 1.2;
        }
    }

    private void at(double delay, Runnable r) { queue.add(new Spawn(clock + delay, r)); }

    private void spawnGroup(Group g, double delay) {
        EnemyKind k = g.kind;
        int n = g.count;
        switch (g.formation) {
            case "V" -> {
                double cx = 300 + rnd.nextDouble() * (W - 600);
                double mid = (n - 1) / 2.0;
                for (int i = 0; i < n; i++) {
                    double hx = cx + (i - mid) * 70, hy = 90 + Math.abs(i - mid) * 32;
                    double d = delay + Math.abs(i - mid) * 0.12;
                    at(d, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.DROP).dropTo(hx, hx, hy, 0)));
                }
            }
            case "LINE" -> {
                double margin = 160, span = W - margin * 2;
                double hy = k == EnemyKind.SCOUT ? 100 : 120 + rnd.nextDouble() * 60;
                for (int i = 0; i < n; i++) {
                    double hx = margin + span * (n == 1 ? 0.5 : i / (n - 1.0));
                    at(delay + i * 0.15, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.DROP).dropTo(hx, hx, hy, 0)));
                }
            }
            case "SWEEP", "SWEEP2" -> {
                boolean fromLeft = rnd.nextBoolean();
                boolean both = g.formation.equals("SWEEP2");
                for (int i = 0; i < n; i++) {
                    boolean left = both ? i % 2 == 0 : fromLeft;
                    double sgn = left ? 1 : -1;
                    double x0 = left ? -60 : W + 60;
                    double[] path = { x0, 60, W / 2.0 - sgn * 120, 520, W / 2.0 + sgn * 260, 80, W / 2.0 + sgn * 700, 760 };
                    at(delay + i * 0.28, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.SWEEP).sweep(path, 6.5)));
                }
            }
            case "SCATTER" -> {
                for (int i = 0; i < n; i++) {
                    double hx = 120 + rnd.nextDouble() * (W - 240), hy = 70 + rnd.nextDouble() * 120;
                    at(delay + i * 0.45, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.DROP).dropTo(hx, hx, hy, 0)));
                }
            }
            case "CROSS" -> {
                for (int i = 0; i < n; i++) {
                    boolean left = (i % 2 == 0) == rnd.nextBoolean();
                    double yl = 90 + i * 70 + rnd.nextDouble() * 40;
                    at(delay + i * 1.5, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.CROSS).cross(left, yl)));
                }
            }
            case "PAIR" -> {
                for (int i = 0; i < n; i++) {
                    double hx = n == 1 ? W / 2.0 : (i == 0 ? W * 0.3 : W * 0.7);
                    at(delay + i * 0.4, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.DROP).dropTo(hx, hx, 90, 0)));
                }
            }
            case "ESCORT" -> {
                double cx = 320 + rnd.nextDouble() * (W - 640);
                at(delay, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.DROP).dropTo(cx, cx, 95, 0)));
                for (int s = -1; s <= 1; s += 2) {
                    double hx = cx + s * 150;
                    at(delay + 0.4, () -> w.addEnemy(new Enemy(EnemyKind.RAIDER, w.hpScale(), Enemy.Entry.DROP).dropTo(hx, hx, 150, 0)));
                }
            }
            default -> { // SINGLE
                double hx = 300 + rnd.nextDouble() * (W - 600);
                at(delay, () -> w.addEnemy(new Enemy(k, w.hpScale(), Enemy.Entry.DROP).dropTo(hx, hx, k == EnemyKind.CARRIER ? 120 : 140, 0)));
            }
        }
    }

    // ------------------------------------------------------------------ hazards

    private void startHazardBurst() {
        Sector s = w.currentSector();
        if (s.hazards.isEmpty()) return;
        hazardEnd = clock + 11;
        hazardTimer = 0.5;
        Hazard h = s.hazards.get(rnd.nextInt(s.hazards.size()));
        w.banner(h.title.toUpperCase(), h.description, s.color);
        if (h == Hazard.GRAVITY_WELL) w.addWell(200 + rnd.nextDouble() * (W - 400), 180, (rnd.nextBoolean() ? 1 : -1) * 50, 24, 13, 230);
    }

    private void updateHazards(double dt) {
        Sector s = w.currentSector();
        boolean burst = clock < hazardEnd;
        // gentle background trickle so hazard sectors always feel alive
        trickle -= dt;
        if (trickle <= 0 && !w.bossActive()) {
            trickle = 5 + rnd.nextDouble() * 3;
            for (Hazard h : s.hazards) {
                if (h == Hazard.ASTEROIDS) w.spawnAsteroid(0);
                if (h == Hazard.MINEFIELD) w.addMine(80 + rnd.nextDouble() * (W - 160), -30, 0, 40);
            }
        }
        if (!burst) return;
        hazardTimer -= dt;
        if (hazardTimer > 0) return;
        for (Hazard h : s.hazards) {
            switch (h) {
                case ASTEROIDS -> { w.spawnAsteroid(rnd.nextInt(10) < 3 ? 0 : (rnd.nextBoolean() ? 1 : 0)); hazardTimer = 0.85; }
                case MINEFIELD -> { w.addMine(80 + rnd.nextDouble() * (W - 160), -30, 0, 50); hazardTimer = 0.75; }
                case ION_STORM -> {
                    w.addStrike(w.player.x + (rnd.nextDouble() - 0.5) * 80, 100);
                    if (rnd.nextBoolean()) w.addStrike(80 + rnd.nextDouble() * (W - 160), 100);
                    hazardTimer = 1.6;
                }
                case GRAVITY_WELL -> hazardTimer = 99;
            }
        }
    }
}
