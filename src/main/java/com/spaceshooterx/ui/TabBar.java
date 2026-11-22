package com.spaceshooterx.ui;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.Input;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;

/** Horizontal tabs with an animated underline; Q / E (or clicks) switch tabs. */
public final class TabBar {
    private final String[] labels;
    private final String[] icons;
    private final double x, y, tabW, h;
    private int index;
    private double underline;
    private final double[] hover;

    public TabBar(double x, double y, double tabW, double h, String[] labels, String[] icons) {
        this.x = x; this.y = y; this.tabW = tabW; this.h = h;
        this.labels = labels; this.icons = icons;
        this.hover = new double[labels.length];
    }

    public int index() { return index; }

    public void set(int i) { index = i; }

    /** Returns true when the tab changed this tick. */
    public boolean update(double dt, Input in, boolean active) {
        underline = Ease.approach(underline, index, 16, dt);
        int before = index;
        for (int i = 0; i < labels.length; i++) {
            boolean h = active && in.mouseIn(x + i * tabW, y, tabW, this.h);
            hover[i] = Ease.approach(hover[i], h || i == index ? 1 : 0, 14, dt);
            if (h && in.clicked()) {
                index = i;
                in.consume();
            }
        }
        if (active) {
            if (in.tabNext()) index = (index + 1) % labels.length;
            if (in.tabPrev()) index = (index + labels.length - 1) % labels.length;
        }
        if (index != before) {
            SoundManager.play(Sfx.UI_TOGGLE);
            return true;
        }
        return false;
    }

    public void render(Graphics2D g) {
        g.setColor(Theme.a(Theme.PANEL_EDGE, 0.6));
        g.fillRect((int) x, (int) (y + h - 1), (int) (tabW * labels.length), 1);
        for (int i = 0; i < labels.length; i++) {
            double tx = x + i * tabW;
            boolean sel = i == index;
            Color c = sel ? Theme.CYAN : Theme.a(Theme.TEXT_2, 0.6 + 0.4 * hover[i]);
            Font f = Theme.bold(17);
            double iw = icons != null ? 22 : 0;
            double total = Draw.width(g, labels[i], f) + iw;
            double sx = tx + (tabW - total) / 2;
            if (icons != null) Assets.drawIcon(g, icons[i], sx, y + h / 2 - 9, 18, c);
            Draw.textMid(g, labels[i], f, c, sx + iw, y + h / 2, Draw.LEFT);
        }
        double ux = x + underline * tabW;
        g.setColor(Theme.CYAN);
        g.fillRect((int) (ux + 16), (int) (y + h - 3), (int) (tabW - 32), 3);
        g.setColor(Theme.a(Theme.CYAN, 0.25));
        g.fillRect((int) (ux + 8), (int) (y + h - 8), (int) (tabW - 16), 8);
        boolean pad = com.spaceshooterx.engine.GameApp.get() != null && com.spaceshooterx.engine.GameApp.get().input().usingPad();
        String l = pad ? "LB" : "Q", r = pad ? "RB" : "E";
        double lw = Draw.keycapWidth(g, l, 22);
        Draw.keycap(g, l, x - 12 - lw, y + h / 2, 22);
        Draw.keycap(g, r, x + tabW * labels.length + 12, y + h / 2, 22);
    }
}
