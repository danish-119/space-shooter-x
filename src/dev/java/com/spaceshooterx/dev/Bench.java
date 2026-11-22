package com.spaceshooterx.dev;

import com.spaceshooterx.data.StageDef;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.screens.PlayScreen;

/**
 * Frame-time benchmark in the real window on the hardware pipeline: autopilots the final boss stage
 * (the heaviest scene) for 40 seconds and reports FPS and render time. {@code ./make.ps1 bench}
 */
public final class Bench {
    public static void main(String[] args) {
        com.spaceshooterx.core.Main.configureJava2D();
        PlayScreen.AA_OFF_FOR_TEST = args.length > 0 && args[0].equals("noaa");
        PlayScreen.devHook = w -> {
            Autopilot.drive(GameApp.get(), w, true);
            w.player.bombs = 0; // keep the screen full of bullets
        };
        GameApp.launch(app -> {
            app.settings().autoFire = true;
            return new PlayScreen(app, StageDef.get(19));
        });
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(6000); // warm-up: JIT, asset caches
                double minFps = 999, sumFps = 0, sumMs = 0, maxMs = 0;
                int n = 0, peakBullets = 0, peakParticles = 0;
                long end = System.currentTimeMillis() + 40_000;
                while (System.currentTimeMillis() < end) {
                    Thread.sleep(500);
                    GameApp app = GameApp.get();
                    double fps = app.fps(), ms = app.frameMs();
                    minFps = Math.min(minFps, fps);
                    sumFps += fps;
                    sumMs += ms;
                    maxMs = Math.max(maxMs, ms);
                    n++;
                    var top = app.screens().top();
                    if (top instanceof PlayScreen ps && ps.world() != null) {
                        peakBullets = Math.max(peakBullets, ps.world().enemyShots.count() + ps.world().playerShots.count());
                        peakParticles = Math.max(peakParticles, ps.world().particles.count());
                    }
                }
                System.out.println("renderer: " + com.spaceshooterx.gfx.Images.pipelineName());
                double[] pf = PlayScreen.PROFILE;
                System.out.printf("PROFILE per frame: backdrop %.2f ms, world %.2f ms, hud %.2f ms%n", pf[0] / pf[3], pf[1] / pf[3], pf[2] / pf[3]);
                System.out.printf("BENCH avg %.1f fps, min %.1f fps, render avg %.2f ms, render max %.2f ms, peak bullets %d, peak particles %d%n",
                    sumFps / n, minFps, sumMs / n, maxMs, peakBullets, peakParticles);
            } catch (InterruptedException ignored) {
            }
            System.exit(0);
        }, "bench");
        t.setDaemon(true);
        t.start();
    }
}
