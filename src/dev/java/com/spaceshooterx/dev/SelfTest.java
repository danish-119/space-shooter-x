package com.spaceshooterx.dev;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.MusicComposer;
import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.*;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.game.Loadout;
import com.spaceshooterx.game.RunResult;
import com.spaceshooterx.game.World;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Svg;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.save.Storage;
import com.spaceshooterx.screens.*;

import java.awt.event.KeyEvent;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Automated checks, run with {@code ./make.ps1 test}:
 * every SVG parses and renders, every sound is finite and audible, saves round-trip, the shop maths holds,
 * every campaign stage and Survival can be completed by an autopilot, and every screen survives random input.
 */
public final class SelfTest {
    private static int passed, failed;
    private static final List<String> failures = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Path profileDir = Paths.get(System.getProperty("ssx.profileDir", "build/test-profile"));
        deleteTree(profileDir);
        long t0 = System.currentTimeMillis();
        check("all SVG art parses and renders", SelfTest::svgs);
        check("every sound effect is finite and audible", SelfTest::sounds);
        check("music tracks compose with sane length and level", SelfTest::music);
        check("profile save/load round-trip", SelfTest::profileRoundTrip);
        check("corrupt save falls back to backup", SelfTest::corruptSave);
        check("shop prices and loadout maths", SelfTest::economy);
        GameApp app = GameApp.headless();
        check("boot screen loads every asset group", () -> boot(app));
        for (int i = 0; i < StageDef.COUNT; i++) {
            int idx = i;
            check("stage " + StageDef.get(i).code() + " " + StageDef.get(i).name + " can be completed", () -> stage(app, idx));
        }
        check("survival reaches wave 6 incl. a boss", () -> survival(app));
        check("player death ends the mission and settles rewards", () -> death(app));
        check("every screen survives random input", () -> screens(app));
        System.out.printf("%n%d passed, %d failed in %.1fs%n", passed, failed, (System.currentTimeMillis() - t0) / 1000.0);
        for (String f : failures) System.out.println("  FAIL " + f);
        System.exit(failed == 0 ? 0 : 1);
    }

    interface Check { String run() throws Exception; }

    private static void check(String name, Check c) {
        long t = System.nanoTime();
        try {
            String note = c.run();
            passed++;
            System.out.printf("  ok   %-58s %6.0f ms  %s%n", name, (System.nanoTime() - t) / 1e6, note == null ? "" : note);
        } catch (Throwable e) {
            failed++;
            failures.add(name + ": " + e);
            System.out.printf("  FAIL %-58s %s%n", name, e);
            e.printStackTrace(System.out);
        }
    }

    private static void assertTrue(boolean v, String msg) { if (!v) throw new AssertionError(msg); }

    // ------------------------------------------------------------------ assets and audio

    private static String svgs() throws Exception {
        Path root = Paths.get("src/main/resources/art");
        int n = 0;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".svg")).toList()) {
                String text = Files.readString(p).replace("{{HULL}}", "#888").replace("{{HULL_LIGHT}}", "#ccc").replace("{{HULL_DARK}}", "#333")
                    .replace("{{ACCENT}}", "#0ff").replace("{{GLOW}}", "#0af").replace("{{C}}", "#fff");
                assertTrue(!text.contains("{{"), "unreplaced token in " + p);
                Svg svg = Svg.parse(text);
                var img = svg.toImage(48, 48);
                long opaque = 0;
                for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) if ((img.getRGB(x, y) >>> 24) > 20) opaque++;
                assertTrue(opaque > 15, "renders empty: " + p);
                n++;
            }
        }
        return n + " files";
    }

    private static String sounds() {
        for (Sfx s : Sfx.values()) {
            float[] b = SoundManager.renderForTest(s);
            double peak = 0;
            for (float v : b) {
                assertTrue(Float.isFinite(v), s + " has NaN");
                peak = Math.max(peak, Math.abs(v));
            }
            assertTrue(peak > 0.3 && peak <= 1.0, s + " peak " + peak);
        }
        return Sfx.values().length + " effects";
    }

    private static String music() {
        StringBuilder sb = new StringBuilder();
        for (Music m : Music.values()) {
            float[] d = MusicComposer.render(m);
            double secs = d.length / 2.0 / 44100;
            double rms = 0;
            for (int i = 0; i < d.length; i += 7) { assertTrue(Float.isFinite(d[i]), m + " NaN"); rms += d[i] * d[i]; }
            rms = Math.sqrt(rms / (d.length / 7.0));
            assertTrue(secs > 3 && secs < 60, m + " length " + secs);
            assertTrue(rms > 0.05, m + " too quiet " + rms);
            sb.append(m).append(String.format("=%.0fs ", secs));
        }
        return sb.toString().trim();
    }

    // ------------------------------------------------------------------ persistence and economy

    private static String profileRoundTrip() {
        Profile p = Profile.load();
        p.earn(12_345);
        p.unlock(ShipType.STRIKER);
        p.setShip(ShipType.STRIKER);
        p.unlock(Skin.CRIMSON);
        p.setSkin(ShipType.STRIKER, Skin.CRIMSON);
        p.setUpgrade(Upgrade.HULL, 3);
        p.unlock(WeaponType.PLASMA);
        p.setWeaponLevel(WeaponType.PLASMA, 4);
        p.recordClear(0, 3);
        p.addStat(Profile.KILLS, 150);
        p.submitScore(9999, 7, ShipType.STRIKER);
        assertTrue(p.save(), "save failed");
        Profile q = Profile.load();
        assertTrue(q.credits() == 12_345, "credits " + q.credits());
        assertTrue(q.ship() == ShipType.STRIKER && q.skin(ShipType.STRIKER) == Skin.CRIMSON, "ship/skin");
        assertTrue(q.upgrade(Upgrade.HULL) == 3 && q.weaponLevel(WeaponType.PLASMA) == 4, "levels");
        assertTrue(q.stars(0) == 3 && q.cleared(0) && q.unlocked(1) && !q.unlocked(2), "campaign");
        assertTrue(q.stat(Profile.KILLS) == 150 && q.leaderboard().size() == 1, "stats");
        List<Achievement> got = q.checkAchievements();
        assertTrue(got.contains(Achievement.CENTURION) && got.contains(Achievement.COLLECTOR), "achievements " + got);
        q.reset();
        assertTrue(Profile.load().credits() == 0, "reset");
        return "ok";
    }

    private static String corruptSave() throws Exception {
        Profile p = Profile.load();
        p.earn(500);
        p.save();
        p.earn(100);
        p.save(); // now main = 600, backup = 500
        Files.writeString(Storage.dir().resolve(Profile.FILE), "garbage \u0000\u0001 not a properties file");
        Profile q = Profile.load();
        assertTrue(q.credits() == 500, "expected backup with 500, got " + q.credits());
        q.reset();
        return "recovered";
    }

    private static String economy() {
        for (WeaponType w : WeaponType.values()) for (int l = 1; l < WeaponType.MAX_LEVEL; l++) assertTrue(w.upgradeCost(l + 1) > w.upgradeCost(l), "weapon cost");
        for (Upgrade u : Upgrade.values()) for (int l = 0; l < u.maxLevel - 1; l++) assertTrue(u.cost(l + 1) > u.cost(l), "upgrade cost");
        Profile p = Profile.load();
        Loadout base = Loadout.from(p);
        p.setUpgrade(Upgrade.HULL, 5);
        p.setUpgrade(Upgrade.REACTOR, 5);
        Loadout up = Loadout.from(p);
        assertTrue(up.hullMax > base.hullMax * 1.5 && up.fireRateMul > base.fireRateMul * 1.3, "upgrades change stats");
        p.reset();
        return String.format("dps p1=%.0f p5=%.0f", base.dps(1), base.dps(5));
    }

    // ------------------------------------------------------------------ gameplay

    private static String boot(GameApp app) throws Exception {
        BootScreen b = new BootScreen(app);
        app.screens().set(b);
        long until = System.currentTimeMillis() + 120_000;
        while (!b.loaded() && System.currentTimeMillis() < until) {
            app.step();
            Thread.sleep(5);
        }
        assertTrue(b.loaded(), "asset loading timed out");
        for (int i = 0; i < 200; i++) app.step();
        app.snapshot();
        return "";
    }

    private static String stage(GameApp app, int index) {
        app.settings().autoFire = true;
        app.settings().difficulty = com.spaceshooterx.core.Difficulty.PILOT;
        Profile p = app.profile();
        // a mid-game loadout so late stages finish in reasonable simulated time
        int sector = index / 4;
        for (Upgrade u : Upgrade.values()) p.setUpgrade(u, Math.min(u.maxLevel, sector));
        p.unlock(WeaponType.PULSE);
        p.setWeaponLevel(WeaponType.PULSE, Math.min(5, 1 + sector));
        Assets.warmSector(StageDef.get(index).sector);
        World w = new World(World.Mode.CAMPAIGN, StageDef.get(index), Loadout.from(p), app.settings());
        Autopilot.reset();
        int ticks = 0, maxTicks = 60 * 60 * 12;
        while (!w.finished() && ticks < maxTicks) {
            Autopilot.drive(app, w, true);
            app.input().poll();
            w.update(GameConfig.DT, app.input());
            ticks++;
            if (ticks % 3600 == 0) app.snapshot(); // exercise rendering paths occasionally
        }
        assertTrue(w.finished(), "did not finish after " + ticks / 60 + "s, state=" + w.state + " wave=" + w.director.waveIndex() + "/" + w.director.wavesTotal() + " enemies=" + w.enemies.size());
        assertTrue(w.victory(), "not a victory");
        RunResult r = RunResult.settle(w, p);
        return String.format("%3ds  kills %3d/%3d  score %,8d  credits %,5d  stars %d", ticks / 60, w.stats.kills, w.stats.spawned, w.stats.score, r.totalCredits, r.starCount());
    }

    private static String survival(GameApp app) {
        app.settings().autoFire = true;
        World w = new World(World.Mode.SURVIVAL, null, Loadout.from(app.profile()), app.settings());
        int ticks = 0;
        boolean sawBoss = false;
        while (w.stats.wave < 6 && ticks < 60 * 60 * 15) {
            Autopilot.drive(app, w, true);
            app.input().poll();
            w.update(GameConfig.DT, app.input());
            sawBoss |= w.boss != null;
            ticks++;
        }
        assertTrue(w.stats.wave >= 6, "only reached wave " + w.stats.wave);
        assertTrue(sawBoss && !w.bossesDefeated.isEmpty(), "no boss fought");
        return "wave " + w.stats.wave + " in " + ticks / 60 + "s";
    }

    private static String death(GameApp app) {
        app.settings().autoFire = false;
        World w = new World(World.Mode.CAMPAIGN, StageDef.get(0), Loadout.from(app.profile()), app.settings());
        int ticks = 0;
        while (!w.finished() && ticks < 60 * 120) {
            w.player.invuln = 0;
            if (w.state == World.State.PLAYING && w.player.alive) w.hurtPlayer(50);
            app.input().poll();
            w.update(GameConfig.DT, app.input());
            ticks++;
        }
        assertTrue(w.finished() && !w.victory() && !w.player.alive, "death flow broken: " + w.state);
        long deaths = app.profile().stat(Profile.DEATHS);
        RunResult.settle(w, app.profile());
        assertTrue(app.profile().stat(Profile.DEATHS) == deaths + 1, "death not counted");
        return "";
    }

    private static String screens(GameApp app) {
        Random rnd = new Random(42);
        app.settings().autoFire = false;
        app.profile().earn(50_000);
        List<Supplier<Screen>> all = List.of(
            () -> new MainMenuScreen(app), () -> new CampaignScreen(app, 0), () -> new HangarScreen(app),
            () -> new ShopScreen(app, 0), () -> new ShopScreen(app, 1), () -> new ShopScreen(app, 2), () -> new ShopScreen(app, 3),
            () -> new SettingsScreen(app, false), () -> new AchievementsScreen(app), () -> new RecordsScreen(app), () -> new ManualScreen(app),
            () -> new LoadingScreen(app, StageDef.get(14)), () -> new PlayScreen(app, StageDef.get(3)), () -> new PlayScreen(app, null));
        int[] keys = { KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_ENTER, KeyEvent.VK_E, KeyEvent.VK_Q,
            KeyEvent.VK_SPACE, KeyEvent.VK_W, KeyEvent.VK_A, KeyEvent.VK_S, KeyEvent.VK_D, KeyEvent.VK_K, KeyEvent.VK_L, KeyEvent.VK_ESCAPE, KeyEvent.VK_BACK_SPACE };
        int frames = 0;
        for (Supplier<Screen> make : all) {
            app.screens().set(make.get());
            for (int i = 0; i < 900; i++) {
                if (rnd.nextInt(6) == 0) {
                    int k = keys[rnd.nextInt(keys.length)];
                    // avoid quitting the JVM through the quit dialog; Escape on the main menu opens it
                    app.input().inject(k, true);
                    app.input().inject(k, false);
                }
                if (rnd.nextInt(25) == 0) app.input().injectClick(rnd.nextInt(GameConfig.WIDTH), rnd.nextInt(GameConfig.HEIGHT));
                app.step();
                if (i % 60 == 0) { app.snapshot(); frames++; }
            }
        }
        return frames + " frames rendered";
    }

    private static void deleteTree(Path p) throws Exception {
        if (!Files.exists(p)) return;
        try (Stream<Path> s = Files.walk(p)) {
            for (Path f : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(f);
        }
    }
}
