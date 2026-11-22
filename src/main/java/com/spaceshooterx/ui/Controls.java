package com.spaceshooterx.ui;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.engine.Action;
import com.spaceshooterx.engine.Input;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.*;

/** Settings-style row controls: slider, toggle, choice and key binding. Each row is label left, control right. */
public final class Controls {
    private Controls() { }

    private static void rowBackground(Graphics2D g, Widget w, double hover) {
        if (hover < 0.01) return;
        g.setColor(Theme.a(Theme.CYAN, 0.07 * hover));
        g.fill(new RoundRectangle2D.Double(w.x, w.y, w.w, w.h, 10, 10));
        g.setColor(Theme.a(Theme.CYAN, 0.8 * hover));
        g.fillRect((int) w.x, (int) (w.y + 8), 3, (int) (w.h - 16));
    }

    private static void label(Graphics2D g, Widget w, String text, String icon) {
        double tx = w.x + 18;
        if (icon != null) {
            Assets.drawIcon(g, icon, tx, w.cy() - 10, 20, Theme.TEXT_2);
            tx += 32;
        }
        Draw.textMid(g, text, Theme.semi(19), Theme.TEXT, tx, w.cy(), Draw.LEFT);
    }

    // ------------------------------------------------------------------ slider

    public static final class Slider extends Widget {
        private final String label, icon;
        private final DoubleSupplier get;
        private final DoubleConsumer set;
        private boolean dragging;

        public Slider(double x, double y, double w, double h, String label, String icon, DoubleSupplier get, DoubleConsumer set) {
            super(x, y, w, h);
            this.label = label; this.icon = icon; this.get = get; this.set = set;
        }

        private double trackX() { return x + w - 300; }
        private double trackW() { return 220; }

        @Override public boolean activate() { return true; }

        @Override public boolean adjust(int dir) {
            double v = Math.round((get.getAsDouble() + dir * 0.05) * 20) / 20.0;
            set.accept(Math.max(0, Math.min(1, v)));
            SoundManager.play(Sfx.UI_TOGGLE, 0, 0.6, 0.8 + get.getAsDouble() * 0.5);
            return true;
        }

        @Override public boolean handle(Input in) {
            boolean overTrack = in.mouseX() >= trackX() - 10 && in.mouseX() <= trackX() + trackW() + 10 && in.mouseY() >= y && in.mouseY() < y + h;
            if (in.clicked() && overTrack) dragging = true;
            if (dragging) {
                if (!in.mouseDown(1)) {
                    dragging = false;
                    SoundManager.play(Sfx.UI_TOGGLE);
                    return true;
                }
                double v = (in.mouseX() - trackX()) / trackW();
                set.accept(Math.max(0, Math.min(1, Math.round(v * 100) / 100.0)));
                in.consume();
                return true;
            }
            return false;
        }

        @Override public void render(Graphics2D g) {
            rowBackground(g, this, hoverAnim);
            label(g, this, label, icon);
            double v = get.getAsDouble();
            double tx = trackX(), tw = trackW(), cy = cy();
            Draw.bar(g, tx, cy - 4, tw, 8, v, Theme.CYAN, Theme.BLUE);
            double kx = tx + tw * v;
            double kr = 9 + hoverAnim * 2 + (dragging ? 2 : 0);
            g.setColor(Theme.a(Theme.CYAN, 0.25 * hoverAnim));
            g.fill(new Ellipse2D.Double(kx - kr - 5, cy - kr - 5, (kr + 5) * 2, (kr + 5) * 2));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(kx - kr, cy - kr, kr * 2, kr * 2));
            g.setColor(Theme.CYAN);
            g.fill(new Ellipse2D.Double(kx - kr * 0.45, cy - kr * 0.45, kr * 0.9, kr * 0.9));
            Draw.textMid(g, Math.round(v * 100) + "%", Theme.bold(18), Theme.TEXT, x + w - 22, cy, Draw.RIGHT);
        }
    }

    // ------------------------------------------------------------------ toggle

    public static final class Toggle extends Widget {
        private final String label, icon;
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;
        private double knob;

        public Toggle(double x, double y, double w, double h, String label, String icon, BooleanSupplier get, Consumer<Boolean> set) {
            super(x, y, w, h);
            this.label = label; this.icon = icon; this.get = get; this.set = set;
            knob = get.getAsBoolean() ? 1 : 0;
        }

        @Override public boolean activate() {
            set.accept(!get.getAsBoolean());
            SoundManager.play(Sfx.UI_TOGGLE, 0, 1, get.getAsBoolean() ? 1.1 : 0.85);
            return true;
        }

        @Override public boolean adjust(int dir) {
            boolean want = dir > 0;
            if (want != get.getAsBoolean()) activate();
            return true;
        }

        @Override public void animate(double dt) {
            super.animate(dt);
            knob += ((get.getAsBoolean() ? 1 : 0) - knob) * Math.min(1, dt * 16);
        }

        @Override public void render(Graphics2D g) {
            rowBackground(g, this, hoverAnim);
            label(g, this, label, icon);
            double sw = 58, sh = 28, sx = x + w - sw - 22, sy = cy() - sh / 2;
            Color on = Theme.CYAN;
            g.setColor(knob > 0.5 ? Theme.a(on, 0.25 + 0.6 * knob) : Theme.a(Color.BLACK, 0.45));
            g.fill(new RoundRectangle2D.Double(sx, sy, sw, sh, sh, sh));
            g.setStroke(Draw.stroke(1.2));
            g.setColor(Theme.a(knob > 0.5 ? on : Theme.PANEL_EDGE, 0.9));
            g.draw(new RoundRectangle2D.Double(sx, sy, sw, sh, sh, sh));
            double kx = sx + 4 + (sw - sh) * knob;
            g.setColor(knob > 0.5 ? Color.WHITE : Theme.TEXT_2);
            g.fill(new Ellipse2D.Double(kx, sy + 4, sh - 8, sh - 8));
            Draw.textMid(g, get.getAsBoolean() ? "ON" : "OFF", Theme.bold(15), get.getAsBoolean() ? Theme.CYAN : Theme.TEXT_3, sx - 14, cy(), Draw.RIGHT);
        }
    }

    // ------------------------------------------------------------------ choice

    public static final class Choice extends Widget {
        private final String label, icon;
        private final String[] options;
        private final IntSupplier get;
        private final IntConsumer set;
        private final Function<Integer, Color> color;
        private double nudge;

        public Choice(double x, double y, double w, double h, String label, String icon, String[] options, IntSupplier get, IntConsumer set,
                      Function<Integer, Color> color) {
            super(x, y, w, h);
            this.label = label; this.icon = icon; this.options = options; this.get = get; this.set = set; this.color = color;
        }

        @Override public boolean activate() { return adjust(1); }

        @Override public boolean adjust(int dir) {
            int n = options.length;
            set.accept(((get.getAsInt() + dir) % n + n) % n);
            nudge = dir;
            SoundManager.play(Sfx.UI_TOGGLE);
            return true;
        }

        @Override public boolean handle(Input in) {
            if (!in.clicked() || !contains(in.mouseX(), in.mouseY())) return false;
            double left = x + w - 250;
            if (in.mouseX() < left + 40) { adjust(-1); in.consume(); return true; }
            return false; // the rest of the row cycles forward via activate()
        }

        @Override public void animate(double dt) {
            super.animate(dt);
            nudge *= Math.exp(-14 * dt);
        }

        @Override public void render(Graphics2D g) {
            rowBackground(g, this, hoverAnim);
            label(g, this, label, icon);
            double right = x + w - 22, left = x + w - 250;
            int i = get.getAsInt();
            Color c = color != null ? color.apply(i) : Theme.TEXT;
            Assets.drawIcon(g, "back", left, cy() - 10, 20, Theme.a(Theme.CYAN, 0.5 + 0.5 * hoverAnim));
            Assets.drawIcon(g, "next", right - 20, cy() - 10, 20, Theme.a(Theme.CYAN, 0.5 + 0.5 * hoverAnim));
            Draw.textMid(g, options[i].toUpperCase(), Theme.bold(18), c, (left + right) / 2 + nudge * 8, cy(), Draw.CENTER);
            // option pips
            double pw = 10, total = options.length * (pw + 4);
            for (int k = 0; k < options.length; k++) {
                g.setColor(k == i ? c : Theme.a(Theme.TEXT_3, 0.5));
                g.fillRect((int) ((left + right) / 2 - total / 2 + k * (pw + 4)), (int) (cy() + 15), (int) pw, 2);
            }
        }
    }

    // ------------------------------------------------------------------ key binding

    public static final class KeyBind extends Widget {
        private final Action action;
        private final com.spaceshooterx.save.Settings settings;
        private int slot = -1;     // slot being captured
        private int hoverSlot;
        private double blink;

        public KeyBind(double x, double y, double w, double h, Action action, com.spaceshooterx.save.Settings settings) {
            super(x, y, w, h);
            this.action = action;
            this.settings = settings;
        }

        private double slotX(int s) { return x + w - 22 - (2 - s) * 130; }

        @Override public boolean activate() {
            slot = hoverSlot;
            return true;
        }

        @Override public boolean adjust(int dir) {
            hoverSlot = dir < 0 ? 0 : 1;
            SoundManager.play(Sfx.UI_HOVER);
            return true;
        }

        @Override public boolean capturing() { return slot >= 0; }

        @Override public boolean handle(Input in) {
            if (slot < 0) {
                if (contains(in.mouseX(), in.mouseY())) hoverSlot = in.mouseX() >= slotX(1) ? 1 : 0;
                return false;
            }
            if (in.padPressed(com.spaceshooterx.engine.Gamepad.B | com.spaceshooterx.engine.Gamepad.START)) {
                slot = -1; // controller can't type keys: B cancels rebinding
                SoundManager.play(Sfx.UI_BACK);
                in.consume();
                return true;
            }
            int k = in.firstPressedKey();
            if (k == KeyEvent.VK_UNDEFINED) return true;
            if (k == KeyEvent.VK_ESCAPE && action != Action.PAUSE) {
                slot = -1;
                SoundManager.play(Sfx.UI_BACK);
            } else if (k == KeyEvent.VK_BACK_SPACE || k == KeyEvent.VK_DELETE) {
                if (!(action == Action.PAUSE && settings.keys(action)[1 - slot] == KeyEvent.VK_UNDEFINED)) settings.bind(action, slot, KeyEvent.VK_UNDEFINED);
                slot = -1;
                SoundManager.play(Sfx.UI_BACK);
            } else {
                settings.bind(action, slot, k);
                slot = -1;
                SoundManager.play(Sfx.UI_CLICK);
            }
            in.consume();
            return true;
        }

        @Override public void animate(double dt) {
            super.animate(dt);
            blink += dt;
        }

        @Override public void render(Graphics2D g) {
            rowBackground(g, this, hoverAnim);
            label(g, this, action.label, null);
            int[] keys = settings.keys(action);
            for (int s = 0; s < 2; s++) {
                double sx = slotX(s), sw = 118, sh = h - 14, sy = cy() - sh / 2;
                boolean cap = slot == s;
                boolean hl = (focused || hovered) && hoverSlot == s;
                RoundRectangle2D r = new RoundRectangle2D.Double(sx, sy, sw, sh, 8, 8);
                g.setColor(cap ? Theme.a(Theme.MAGENTA, 0.2 + 0.15 * Math.sin(blink * 8)) : Theme.a(Color.BLACK, hl ? 0.25 : 0.4));
                g.fill(r);
                g.setStroke(Draw.stroke(1.2));
                g.setColor(cap ? Theme.MAGENTA : (hl ? Theme.CYAN : Theme.a(Theme.PANEL_EDGE, 0.9)));
                g.draw(r);
                String txt = cap ? "PRESS A KEY" : Action.keyName(keys[s]).toUpperCase();
                Draw.textMid(g, txt, Theme.bold(cap ? 13 : 16), cap ? Theme.MAGENTA : (keys[s] == KeyEvent.VK_UNDEFINED ? Theme.TEXT_3 : Theme.TEXT),
                    sx + sw / 2, cy(), Draw.CENTER);
            }
        }
    }
}
