package com.spaceshooterx.ui;

import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.Input;

import java.awt.Graphics2D;

/** Base class for interactive UI elements. Handles hover/focus/press animation state. */
public abstract class Widget {
    public double x, y, w, h;
    public boolean enabled = true;
    public boolean visible = true;
    /** Animated 0..1 values for rendering. */
    protected double hoverAnim, focusAnim, pressAnim;
    protected boolean hovered, focused;
    /** Tooltip / help line shown by screens for the focused widget. */
    public String hint;

    protected Widget(double x, double y, double w, double h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }

    public double cx() { return x + w / 2; }
    public double cy() { return y + h / 2; }

    public boolean focusable() { return visible && enabled; }

    /** Animations; called every tick by the group. */
    public void animate(double dt) {
        hoverAnim = Ease.approach(hoverAnim, hovered || focused ? 1 : 0, 14, dt);
        focusAnim = Ease.approach(focusAnim, focused ? 1 : 0, 14, dt);
        pressAnim = Math.max(0, pressAnim - dt * 5);
    }

    /** Activated by click or the confirm key. Return true if it did something. */
    public abstract boolean activate();

    /** Left/right adjustment for sliders and choices. Return true if handled. */
    public boolean adjust(int dir) { return false; }

    /** Per-tick input for widgets that need more than activate/adjust (dragging, key capture). */
    public boolean handle(Input in) { return false; }

    /** True while the widget captures all input (e.g. waiting for a key to bind). */
    public boolean capturing() { return false; }

    public abstract void render(Graphics2D g);

    public void press() { pressAnim = 1; }
}
