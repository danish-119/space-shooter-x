package com.spaceshooterx.engine;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.Path2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Owns the screen stack, the transition between screens (a diagonal wipe through black) and the global
 * toast notifications shown above everything.
 */
public final class ScreenManager {
    private static final double OUT = 0.28, IN = 0.34;

    private final GameApp app;
    private final List<Screen> stack = new ArrayList<>();
    private Screen pending;
    private boolean pendingClear;
    private double transition = -1; // <0 idle, 0..OUT fading out, OUT..OUT+IN fading in
    private final ArrayDeque<Toast> toasts = new ArrayDeque<>();
    private Toast activeToast;

    public record Toast(String title, String body, String icon, Color color) { }

    public ScreenManager(GameApp app) { this.app = app; }

    public Screen top() { return stack.isEmpty() ? null : stack.get(stack.size() - 1); }

    public boolean transitioning() { return transition >= 0; }

    /** Replaces the whole stack with {@code next}, with the wipe transition. */
    public void go(Screen next) {
        if (transition >= 0 && transition < OUT) { pending = next; pendingClear = true; return; }
        pending = next;
        pendingClear = true;
        transition = 0;
    }

    /** Replaces the whole stack immediately (no transition). */
    public void set(Screen next) {
        for (int i = stack.size() - 1; i >= 0; i--) stack.get(i).exit();
        stack.clear();
        stack.add(next);
        next.enter();
        applyMusic();
    }

    /** Pushes an overlay or sub-screen on top without a transition. */
    public void push(Screen s) {
        stack.add(s);
        s.enter();
        app.input().consume();
        applyMusic();
    }

    /** Pops the top screen. */
    public void pop() {
        if (stack.size() <= 1) return;
        Screen s = stack.remove(stack.size() - 1);
        s.exit();
        app.input().consume();
        Screen t = top();
        if (t != null) t.resume();
        applyMusic();
    }

    public void pop(Screen s) { if (top() == s) pop(); }

    public void toast(String title, String body, String icon, Color color) {
        toasts.add(new Toast(title, body, icon, color));
    }

    private double toastTime;

    public void update(double dt) {
        if (transition >= 0) {
            double before = transition;
            transition += dt;
            if (before < OUT && transition >= OUT && pending != null) {
                if (pendingClear) {
                    for (int i = stack.size() - 1; i >= 0; i--) stack.get(i).exit();
                    stack.clear();
                }
                stack.add(pending);
                pending.enter();
                pending = null;
                app.input().consume();
                applyMusic();
            }
            if (transition >= OUT + IN) transition = -1;
        }
        int n = stack.size();
        for (int i = 0; i < n && i < stack.size(); i++) {
            stack.get(i).tick(dt, i == stack.size() - 1 && transition < 0);
        }
        // toasts
        if (activeToast == null && !toasts.isEmpty()) {
            activeToast = toasts.poll();
            toastTime = 0;
        }
        if (activeToast != null) {
            toastTime += dt;
            if (toastTime > 3.6) activeToast = null;
        }
    }

    public void render(Graphics2D g) {
        int base = 0;
        for (int i = stack.size() - 1; i >= 0; i--) {
            if (!stack.get(i).overlay()) { base = i; break; }
        }
        for (int i = base; i < stack.size(); i++) stack.get(i).render(g);
        renderToast(g);
        if (transition >= 0) renderWipe(g);
    }

    private void renderWipe(Graphics2D g) {
        double p;
        if (transition < OUT) p = Ease.inCubic(transition / OUT);
        else p = 1 - Ease.outCubic((transition - OUT) / IN);
        int w = GameConfig.WIDTH, h = GameConfig.HEIGHT;
        double slant = 260;
        double edge = -slant + (w + slant * 2) * p;
        Path2D.Double poly = new Path2D.Double();
        poly.moveTo(-10, -10);
        poly.lineTo(edge + slant, -10);
        poly.lineTo(edge, h + 10);
        poly.lineTo(-10, h + 10);
        poly.closePath();
        g.setColor(Theme.BG);
        g.fill(poly);
        // glowing leading edge
        g.setStroke(Draw.stroke(3));
        g.setColor(Theme.a(Theme.CYAN, 0.8 * Math.sin(p * Math.PI)));
        g.drawLine((int) (edge + slant), -10, (int) edge, h + 10);
        g.setColor(Theme.a(Theme.MAGENTA, 0.5 * Math.sin(p * Math.PI)));
        g.drawLine((int) (edge + slant - 10), -10, (int) edge - 10, h + 10);
    }

    private void renderToast(Graphics2D g) {
        if (activeToast == null) return;
        double t = toastTime;
        double in = Ease.outBack(Math.min(1, t / 0.45));
        double out = t > 3.1 ? Ease.inCubic((t - 3.1) / 0.5) : 0;
        double w = 420, h = 74;
        double y = GameConfig.HEIGHT - h - 112;
        double x = GameConfig.WIDTH + 10 - (w + 34) * in + (w + 40) * out;
        Draw.panel(g, x, y, w, h, activeToast.color());
        double ix = x + 20, iy = y + h / 2;
        g.setColor(Theme.a(activeToast.color(), 0.16));
        g.fillOval((int) ix - 2, (int) iy - 22, 44, 44);
        Assets.drawIcon(g, activeToast.icon(), ix + 8, iy - 14, 28, activeToast.color());
        Draw.text(g, activeToast.title(), Theme.bold(13), activeToast.color(), x + 80, y + 28, Draw.LEFT);
        Draw.text(g, activeToast.body(), Theme.bold(20), Theme.TEXT, x + 80, y + 52, Draw.LEFT);
    }

    private void applyMusic() {
        for (int i = stack.size() - 1; i >= 0; i--) {
            Music m = stack.get(i).music();
            if (m != null) {
                SoundManager.music(m);
                return;
            }
        }
    }

    public void focusLost() {
        Screen t = top();
        if (t != null) t.focusLost();
    }

    public List<Screen> stack() { return stack; }
}
