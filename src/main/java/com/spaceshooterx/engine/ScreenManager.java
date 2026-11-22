package com.spaceshooterx.engine;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Images;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Owns the screen stack, the transition between screens (a crossfade: a snapshot of the old screen fades
 * and drifts forward over the new one, never through black) and the global toast notifications.
 */
public final class ScreenManager {
    private static final double FADE = 0.38;

    private final GameApp app;
    private final List<Screen> stack = new ArrayList<>();
    private Screen pending;
    private boolean pendingClear;
    private double transition = -1; // <0 idle, 0..FADE crossfading
    private boolean snapshotWanted;  // go() was called; the next render captures the old screen
    private BufferedImage snapshot;
    private final ArrayDeque<Toast> toasts = new ArrayDeque<>();
    private Toast activeToast;

    public record Toast(String title, String body, String icon, Color color) { }

    public ScreenManager(GameApp app) { this.app = app; }

    public Screen top() { return stack.isEmpty() ? null : stack.get(stack.size() - 1); }

    public boolean transitioning() { return transition >= 0 || pending != null; }

    /** Replaces the whole stack with {@code next}, crossfading from the current screen. */
    public void go(Screen next) {
        pending = next;
        pendingClear = true;
        snapshotWanted = true;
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
        // switch once the old screen has been captured (or straight away if nothing was ever drawn)
        if (pending != null && (!snapshotWanted || stack.isEmpty())) {
            if (pendingClear) {
                for (int i = stack.size() - 1; i >= 0; i--) stack.get(i).exit();
                stack.clear();
            }
            stack.add(pending);
            pending.enter();
            pending = null;
            snapshotWanted = false;
            app.input().consume();
            applyMusic();
            transition = snapshot != null ? 0 : -1;
        } else if (transition >= 0) {
            transition += dt;
            if (transition >= FADE) {
                transition = -1;
                snapshot = null;
            }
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
        if (snapshotWanted && !stack.isEmpty()) {
            // capture exactly what is on screen now (including a crossfade still in progress)
            BufferedImage img = Images.opaque(GameConfig.WIDTH, GameConfig.HEIGHT);
            Graphics2D sg = img.createGraphics();
            sg.setRenderingHints(g.getRenderingHints());
            sg.setColor(Theme.BG);
            sg.fillRect(0, 0, GameConfig.WIDTH, GameConfig.HEIGHT);
            renderStack(sg);
            sg.dispose();
            snapshot = img;
            snapshotWanted = false;
        }
        renderStack(g);
        renderToast(g);
    }

    private void renderStack(Graphics2D g) {
        int base = 0;
        for (int i = stack.size() - 1; i >= 0; i--) {
            if (!stack.get(i).overlay()) { base = i; break; }
        }
        for (int i = base; i < stack.size(); i++) stack.get(i).render(g);
        if (transition >= 0 && snapshot != null) renderCrossfade(g);
    }

    /** The old screen fades out while drifting slightly towards the viewer, revealing the new one beneath. */
    private void renderCrossfade(Graphics2D g) {
        double p = Ease.outCubic(Math.min(1, transition / FADE));
        float alpha = (float) (1 - p);
        if (alpha <= 0.01f) return;
        double scale = 1 + 0.035 * p;
        int w = GameConfig.WIDTH, h = GameConfig.HEIGHT;
        Composite oc = g.getComposite();
        AffineTransform ot = g.getTransform();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g.translate(w / 2.0, h / 2.0);
        g.scale(scale, scale);
        g.drawImage(snapshot, -w / 2, -h / 2, null);
        g.setTransform(ot);
        g.setComposite(oc);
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
