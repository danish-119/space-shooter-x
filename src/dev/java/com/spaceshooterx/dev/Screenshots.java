package com.spaceshooterx.dev;

import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.*;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.game.RunResult;
import com.spaceshooterx.game.World;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.screens.*;

import javax.imageio.ImageIO;
import java.io.File;
import java.util.function.Supplier;

/** Renders every screen (and a few gameplay moments) to PNGs for visual review: {@code ./make.ps1 shots}. */
public final class Screenshots {
    private static GameApp app;
    private static File dir;

    public static void main(String[] args) throws Exception {
        dir = new File(args.length > 0 ? args[0] : "build/shots");
        dir.mkdirs();
        app = GameApp.headless();
        // a mid-campaign pilot so menus show real content
        Profile p = app.profile();
        p.reset();
        p.earn(18_750);
        p.addXp(9000);
        for (int i = 0; i < 9; i++) p.recordClear(i, 1 + (i % 3));
        p.unlock(ShipType.STRIKER);
        p.unlock(ShipType.BULWARK);
        p.unlock(WeaponType.SCATTER);
        p.unlock(WeaponType.PLASMA);
        p.setWeaponLevel(WeaponType.PULSE, 3);
        p.setUpgrade(Upgrade.HULL, 2);
        p.setUpgrade(Upgrade.SHIELD, 1);
        p.setUpgrade(Upgrade.MISSILE_POD, 1);
        p.unlock(Skin.CRIMSON);
        p.addStat(Profile.KILLS, 1240);
        p.submitScore(184_220, 14, ShipType.STRIKER);
        p.submitScore(96_410, 9, ShipType.VANGUARD);
        p.submitScore(51_900, 6, ShipType.VANGUARD);
        p.maxStat(Profile.SURVIVAL_BEST_WAVE, 14);
        p.checkAchievements();

        BootScreen boot = new BootScreen(app);
        app.screens().set(boot);
        while (!boot.loaded()) { app.step(); Thread.sleep(5); }
        shot("01-boot", boot, 240);
        shot("02-main-menu", () -> new MainMenuScreen(app), 90);
        shot("03-campaign", () -> new CampaignScreen(app, 9), 60);
        shot("04-hangar", () -> new HangarScreen(app), 60);
        shot("05-shop-ships", () -> new ShopScreen(app, 0), 40);
        shot("06-shop-systems", () -> new ShopScreen(app, 2), 40);
        shot("07-shop-skins", () -> new ShopScreen(app, 3), 40);
        shot("08-settings", () -> new SettingsScreen(app, false), 40);
        shot("09-achievements", () -> new AchievementsScreen(app), 40);
        shot("10-records", () -> new RecordsScreen(app), 40);
        shot("11-manual", () -> new ManualScreen(app), 40);
        app.screens().set(new ManualScreen(app));
        for (int i = 0; i < 4; i++) { // E = next tab, four times to reach CREDITS
            app.input().inject(java.awt.event.KeyEvent.VK_E, true); app.step();
            app.input().inject(java.awt.event.KeyEvent.VK_E, false); app.step();
        }
        for (int i = 0; i < 40; i++) { app.step(); Thread.sleep(4); }
        save("11c-credits");
        LoadingScreen ls = new LoadingScreen(app, StageDef.get(9));
        app.screens().set(ls);
        for (int i = 0; i < 70; i++) { app.step(); Thread.sleep(4); }
        save("11b-mission-loading");
        app.settings().autoFire = true;
        gameplay("12-play-kepler", StageDef.get(1), 60 * 18, false);
        gameplay("13-play-ion", StageDef.get(9), 60 * 25, false);
        gameplay("14-boss-ironclad", StageDef.get(3), 0, true);
        gameplay("15-boss-omega", StageDef.get(19), 0, true);
        // pause overlay
        PlayScreen ps = new PlayScreen(app, StageDef.get(5));
        app.screens().set(ps);
        for (int i = 0; i < 60 * 12; i++) { Autopilot.drive(app, ps.world(), true); app.step(); }
        app.screens().push(new PauseScreen(app, ps));
        for (int i = 0; i < 30; i++) app.step();
        save("16-pause");
        // results
        World w = runToEnd(StageDef.get(2));
        app.screens().set(new ResultsScreen(app, RunResult.settle(w, app.profile())));
        for (int i = 0; i < 60 * 6; i++) app.step();
        save("17-results");
        app.screens().set(new MainMenuScreen(app));
        app.screens().push(Dialog.purchase(app, "Phantom", "Experimental stealth wing with a Chrono Field.", 7500, () -> { }));
        for (int i = 0; i < 30; i++) app.step();
        save("18-dialog");
        System.out.println("Screenshots written to " + dir.getAbsolutePath());
        System.exit(0);
    }

    private static void shot(String name, Supplier<Screen> make, int ticks) throws Exception {
        shot(name, make.get(), ticks);
    }

    private static void shot(String name, Screen s, int ticks) throws Exception {
        if (app.screens().top() != s) app.screens().set(s);
        for (int i = 0; i < ticks; i++) app.step();
        save(name);
    }

    private static void save(String name) throws Exception {
        ImageIO.write(app.snapshot(), "png", new File(dir, name + ".png"));
        System.out.println("  " + name);
    }

    private static void gameplay(String name, StageDef stage, int ticks, boolean untilBoss) throws Exception {
        PlayScreen ps = new PlayScreen(app, stage);
        app.screens().set(ps);
        int t = 0;
        while (t < 60 * 900) {
            Autopilot.drive(app, ps.world(), true);
            app.step();
            t++;
            if (!untilBoss && t >= ticks) break;
            if (untilBoss && ps.world().boss != null && ps.world().boss.t > 9) break;
        }
        save(name);
    }

    private static World runToEnd(StageDef stage) {
        World w = new World(World.Mode.CAMPAIGN, stage, com.spaceshooterx.game.Loadout.from(app.profile()), app.settings());
        int t = 0;
        while (!w.finished() && t < 60 * 600) {
            Autopilot.drive(app, w, true);
            app.input().poll();
            w.update(GameConfig.DT, app.input());
            t++;
        }
        return w;
    }
}
