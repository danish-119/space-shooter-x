package com.spaceshooterx.dev;

import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.entities.Enemy;
import com.spaceshooterx.game.World;

import java.awt.event.KeyEvent;

/** A simple bot used by tests and screenshots: steers under the nearest target and keeps firing. */
final class Autopilot {
    private Autopilot() { }

    private static boolean left, right, up, down;
    private static int tick;

    static void drive(GameApp app, World w, boolean godMode) {
        if (godMode) w.player.invuln = Math.max(w.player.invuln, 1);
        double tx = w.player.x, ty = 560;
        if (w.boss != null && !w.boss.dying) {
            tx = w.boss.x;
            // Omega hides behind shield drones: shoot the lowest one first
            double low = -1;
            for (var n : w.boss.nodes) if (n.alive && n.y > low) { low = n.y; tx = n.x; }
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
        boolean l = tx < w.player.x - 14, r = tx > w.player.x + 14, u = ty < w.player.y - 20, d = ty > w.player.y + 20;
        // re-send every key twice a second, so a release swallowed by a screen change can't leave one stuck
        boolean sync = ++tick % 30 == 0;
        key(app, KeyEvent.VK_A, l, left, sync);
        key(app, KeyEvent.VK_D, r, right, sync);
        key(app, KeyEvent.VK_W, u, up, sync);
        key(app, KeyEvent.VK_S, d, down, sync);
        left = l; right = r; up = u; down = d;
    }

    private static void key(GameApp app, int code, boolean now, boolean before, boolean sync) {
        if (now != before || sync) app.input().inject(code, now);
    }

    static void reset() { left = right = up = down = false; tick = 0; }
}
