package com.spaceshooterx.ui;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.engine.Input;

import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/**
 * A set of widgets with unified mouse and keyboard handling: hover, spatial arrow-key navigation,
 * Enter/Space to activate, left/right to adjust, plus the matching sounds.
 */
public final class UiGroup {
    private final List<Widget> widgets = new ArrayList<>();
    private Widget focus;
    private boolean keyboardMode;

    public <T extends Widget> T add(T w) {
        widgets.add(w);
        return w;
    }

    public void clear() {
        widgets.clear();
        focus = null;
    }

    public List<Widget> widgets() { return widgets; }

    public Widget focus() { return focus; }

    public void setFocus(Widget w) {
        if (focus != null) focus.focused = false;
        focus = w;
        if (w != null) w.focused = true;
    }

    public boolean capturing() { return focus != null && focus.capturing(); }

    /** Processes input. Returns true if a widget consumed it. */
    public boolean update(double dt, Input in, boolean active) {
        for (Widget w : widgets) w.animate(dt);
        if (!active) {
            for (Widget w : widgets) w.hovered = false;
            return false;
        }
        if (focus != null && !focus.focusable()) setFocus(null);
        if (focus != null && focus.capturing()) {
            focus.handle(in);
            return true;
        }
        // mouse hover
        boolean any = false;
        if (in.mouseMoved()) keyboardMode = false;
        for (Widget w : widgets) {
            boolean h = w.focusable() && w.contains(in.mouseX(), in.mouseY());
            if (h && !w.hovered && !keyboardMode) {
                SoundManager.play(Sfx.UI_HOVER);
                if (focus != w) setFocus(w);
            }
            w.hovered = h && !keyboardMode;
            any |= h;
        }
        for (Widget w : widgets) {
            if (w.focusable() && w.handle(in)) return true;
        }
        if (in.clicked()) {
            for (Widget w : widgets) {
                if (w.focusable() && w.contains(in.mouseX(), in.mouseY())) {
                    setFocus(w);
                    fire(w);
                    in.consume();
                    return true;
                }
            }
        }
        // keyboard navigation
        int dx = 0, dy = 0;
        if (in.navUp()) dy = -1;
        else if (in.navDown()) dy = 1;
        else if (in.navLeft()) dx = -1;
        else if (in.navRight()) dx = 1;
        if (dx != 0 || dy != 0) {
            keyboardMode = true;
            if (focus == null) {
                Widget first = firstFocusable();
                if (first != null) { setFocus(first); SoundManager.play(Sfx.UI_HOVER); }
                return true;
            }
            if (dx != 0 && focus.adjust(dx)) return true;
            Widget n = neighbour(focus, dx, dy);
            if (n != null) {
                setFocus(n);
                SoundManager.play(Sfx.UI_HOVER);
            }
            return true;
        }
        if (in.confirm() && focus != null && focus.focusable()) {
            keyboardMode = true;
            fire(focus);
            in.consume();
            return true;
        }
        return any;
    }

    private void fire(Widget w) {
        w.press();
        if (w.activate()) {
            if (!(w instanceof Button b) || b.sound) SoundManager.play(Sfx.UI_CLICK);
        } else {
            SoundManager.play(Sfx.UI_ERROR);
        }
    }

    private Widget firstFocusable() {
        for (Widget w : widgets) if (w.focusable()) return w;
        return null;
    }

    /** Nearest focusable widget in the given direction (weighted towards straight lines). */
    private Widget neighbour(Widget from, int dx, int dy) {
        Widget best = null;
        double bestScore = Double.MAX_VALUE;
        for (Widget w : widgets) {
            if (w == from || !w.focusable()) continue;
            double vx = w.cx() - from.cx(), vy = w.cy() - from.cy();
            double along = vx * dx + vy * dy;
            if (along <= 4) continue;
            double across = Math.abs(dx != 0 ? vy : vx);
            double score = along + across * 2.2;
            if (score < bestScore) { bestScore = score; best = w; }
        }
        if (best == null) {
            // wrap around vertically for simple lists
            if (dy != 0) {
                double extreme = dy > 0 ? Double.MAX_VALUE : -Double.MAX_VALUE;
                for (Widget w : widgets) {
                    if (w == from || !w.focusable()) continue;
                    if (Math.abs(w.cx() - from.cx()) > 40) continue;
                    if ((dy > 0 && w.cy() < extreme) || (dy < 0 && w.cy() > extreme)) { extreme = w.cy(); best = w; }
                }
            }
        }
        return best;
    }

    public void render(Graphics2D g) {
        for (Widget w : widgets) if (w.visible) w.render(g);
    }
}
