package com.spaceshooterx.dev;

import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.entities.Enemy;
import com.spaceshooterx.game.World;

import java.awt.event.KeyEvent;

/** A simple bot used by tests and screenshots: steers under the nearest target and keeps firing. */
final class Autopilot {
    private Autopilot() { }

    private static boolean left, right, up;

    static void drive(GameApp app, World w, boolean godMode) {
        if (godMode) w.player.invuln = Math.max(w.player.invuln, 1);
        double tx = w.player.x, ty = 560;
        if (w.boss != null && !w.boss.dying) {
            tx = w.boss.x;
        } else {
            double best = Double.MAX_VALUE;
            for (Enemy e : w.enemies) {
                double d = Math.abs(e.x - w.player.x) + Math.max(0, e.y - 400) * 3;
                if (d < best) { best = d; tx = e.x; }
            }
            if (!w.pickups.isEmpty()) {
                var p = w.pickups.get(0);
                if (w.enemies.isEmpty()) { tx = p.x; ty = Math.max(200, p.y); }
            }
        }
        boolean l = tx < w.player.x - 14, r = tx > w.player.x + 14, u = ty < w.player.y - 20;
        key(app, KeyEvent.VK_A, l, left);
        key(app, KeyEvent.VK_D, r, right);
        key(app, KeyEvent.VK_W, u, up);
        left = l; right = r; up = u;
    }

    private static void key(GameApp app, int code, boolean now, boolean before) {
        if (now != before) app.input().inject(code, now);
    }

    static void reset() { left = right = up = false; }
}
