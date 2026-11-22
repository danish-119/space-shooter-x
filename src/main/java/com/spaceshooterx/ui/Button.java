package com.spaceshooterx.ui;

import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;
import java.awt.geom.Path2D;
import java.util.function.BooleanSupplier;

/** Buttons in four styles. All share hover glow, press squash and the chamfered shape language. */
public class Button extends Widget {
    public enum Style { PRIMARY, SECONDARY, DANGER, MENU }

    public String label;
    public String icon;
    public Style style;
    public Color accent = Theme.CYAN;
    public String sub;
    public String badge;
    public boolean sound = true;
    private final BooleanSupplier action;

    public Button(double x, double y, double w, double h, String label, String icon, Style style, BooleanSupplier action) {
        super(x, y, w, h);
        this.label = label;
        this.icon = icon;
        this.style = style;
        this.action = action;
    }

    /** Convenience for actions that always succeed. */
    public static Button of(double x, double y, double w, double h, String label, String icon, Style style, Runnable r) {
        return new Button(x, y, w, h, label, icon, style, () -> { r.run(); return true; });
    }

    @Override public boolean activate() { return enabled && action.getAsBoolean(); }

    @Override
    public void render(Graphics2D g) {
        double hv = hoverAnim, pr = pressAnim;
        double s = 1 - pr * 0.04;
        double bx = x + w * (1 - s) / 2, by = y + h * (1 - s) / 2, bw = w * s, bh = h * s;
        switch (style) {
            case MENU -> renderMenu(g, bx, by, bw, bh, hv);
            default -> renderBox(g, bx, by, bw, bh, hv);
        }
    }

    private static final java.util.Map<String, com.spaceshooterx.gfx.Sprite> BOX_CACHE = new java.util.LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, com.spaceshooterx.gfx.Sprite> e) { return size() > 300; }
    };

    /** The box (fill, glow, edge) is cached as a bitmap per size, style and hover step; only label and sheen are drawn live. */
    private void renderBox(Graphics2D g, double bx, double by, double bw, double bh, double hv) {
        int step = (int) Math.round(hv * 4);
        String key = Math.round(bw) + "x" + Math.round(bh) + ":" + style + ":" + accent.getRGB() + ":" + enabled + ":" + step;
        com.spaceshooterx.gfx.Sprite sp;
        synchronized (BOX_CACHE) {
            sp = BOX_CACHE.get(key);
            if (sp == null) {
                double s = com.spaceshooterx.gfx.Assets.scale();
                int pad = 6;
                java.awt.image.BufferedImage img = com.spaceshooterx.gfx.Images.translucent((int) Math.ceil((bw + pad * 2) * s), (int) Math.ceil((bh + pad * 2) * s));
                Graphics2D bg = img.createGraphics();
                com.spaceshooterx.gfx.Images.quality(bg);
                bg.scale(s, s);
                boxShape(bg, pad, pad, bw, bh, step / 4.0);
                bg.dispose();
                sp = new com.spaceshooterx.gfx.Sprite(img, bw + pad * 2, bh + pad * 2);
                BOX_CACHE.put(key, sp);
            }
        }
        g.drawImage(sp.frames[0], (int) Math.round(bx - 6), (int) Math.round(by - 6), (int) Math.round(sp.w), (int) Math.round(sp.h), null);
        renderBoxContent(g, bx, by, bw, bh, hv);
    }

    private void boxShape(Graphics2D g, double bx, double by, double bw, double bh, double hv) {
        double cut = Math.min(12, bh * 0.3);
        Path2D shape = Draw.chamfer(bx, by, bw, bh, cut);
        Color base = switch (style) { case DANGER -> Theme.RED; case PRIMARY -> accent; default -> Theme.TEXT_2; };
        boolean filled = style == Style.PRIMARY || style == Style.DANGER;
        if (!enabled) {
            g.setColor(Theme.a(Color.BLACK, 0.35));
            g.fill(shape);
            g.setStroke(Draw.stroke(1));
            g.setColor(Theme.a(Theme.TEXT_3, 0.5));
            g.draw(shape);
        } else if (filled) {
            // outer glow on hover
            if (hv > 0.01) {
                g.setColor(Theme.a(base, 0.18 * hv));
                g.fill(Draw.chamfer(bx - 4, by - 4, bw + 8, bh + 8, cut + 3));
            }
            g.setPaint(new GradientPaint((float) bx, (float) by, Theme.a(lighten(base, 0.25 + 0.2 * hv), 0.95),
                (float) bx, (float) (by + bh), Theme.a(base.darker(), 0.95)));
            g.fill(shape);
            g.setColor(Theme.a(Color.WHITE, 0.25 + 0.3 * hv));
            g.setStroke(Draw.stroke(1.2));
            g.draw(shape);
        } else {
            g.setColor(Theme.a(Theme.PANEL_HI, 0.75 + 0.2 * hv));
            g.fill(shape);
            g.setColor(Theme.a(Theme.CYAN, 0.08 * hv));
            g.fill(shape);
            g.setStroke(Draw.stroke(1.2));
            g.setColor(Theme.a(hv > 0.5 ? Theme.CYAN : Theme.PANEL_EDGE, 0.6 + 0.4 * hv));
            g.draw(shape);
        }
    }

    private void renderBoxContent(Graphics2D g, double bx, double by, double bw, double bh, double hv) {
        double cut = Math.min(12, bh * 0.3);
        boolean filled = style == Style.PRIMARY || style == Style.DANGER;
        // sheen sweep across a hovered primary button (cheap: a single clipped rectangle)
        if (filled && enabled && hv > 0.05) {
            Shape clip = g.getClip();
            g.clip(Draw.chamfer(bx, by, bw, bh, cut));
            double sx = bx - 60 + (bw + 120) * ((System.nanoTime() / 1.2e9) % 1.0);
            g.setColor(Theme.a(Color.WHITE, 0.16 * hv));
            g.fillRect((int) sx, (int) by, 34, (int) bh + 1);
            g.setClip(clip);
        }
        Color fg = !enabled ? Theme.TEXT_3 : (filled ? Theme.TEXT_DARK : Theme.a(Theme.TEXT, 0.85 + 0.15 * hv));
        Font f = Theme.bold((float) Math.min(22, bh * 0.42));
        double iconSize = Math.min(24, bh * 0.46);
        double tw = Draw.width(g, label, f) + (icon != null ? iconSize + 10 : 0);
        double tx = bx + (bw - tw) / 2;
        if (icon != null) {
            Assets.drawIcon(g, icon, tx, by + (bh - iconSize) / 2, (int) Math.round(iconSize), fg);
            tx += iconSize + 10;
        }
        Draw.textMid(g, label, f, fg, tx, by + bh / 2 + (sub != null ? -7 : 0), Draw.LEFT);
        if (sub != null) Draw.textMid(g, sub, Theme.semi(13), filled ? Theme.a(Theme.TEXT_DARK, 0.75) : Theme.TEXT_3, bx + bw / 2, by + bh / 2 + 12, Draw.CENTER);
        if (focused && focusAnim > 0.05 && enabled) focusRing(g, bx, by, bw, bh, cut);
    }

    private void renderMenu(Graphics2D g, double bx, double by, double bw, double bh, double hv) {
        double slide = hv * 14;
        // background fades in on hover
        if (hv > 0.01) {
            g.setPaint(new GradientPaint((float) bx, 0, Theme.a(accent, 0.22 * hv), (float) (bx + bw), 0, Theme.a(accent, 0)));
            g.fill(Draw.chamfer(bx, by, bw, bh, 10));
        }
        // accent bar grows on hover
        g.setColor(Theme.a(accent, 0.35 + 0.65 * hv));
        g.fillRect((int) bx, (int) (by + bh * (0.5 - 0.35 * (0.3 + 0.7 * hv))), 3, (int) (bh * 0.7 * (0.3 + 0.7 * hv)));
        Color fg = !enabled ? Theme.TEXT_3 : (hv > 0.5 ? Color.WHITE : Theme.a(Theme.TEXT, 0.82));
        double ix = bx + 22 + slide;
        int is = 24;
        if (icon != null) Assets.drawIcon(g, icon, ix, by + (bh - is) / 2, is, enabled ? (hv > 0.5 ? accent : Theme.TEXT_2) : Theme.TEXT_3);
        double tx = ix + (icon != null ? is + 16 : 0);
        Draw.textMid(g, label, Theme.bold(24), fg, tx, by + bh / 2 + (sub != null ? -8 : 0), Draw.LEFT);
        if (sub != null) Draw.textMid(g, sub, Theme.semi(14), enabled ? Theme.TEXT_3 : Theme.a(Theme.TEXT_3, 0.6), tx, by + bh / 2 + 13, Draw.LEFT);
        if (badge != null) Draw.tag(g, badge, bx + bw - Draw.width(g, badge, Theme.bold(12)) - 30, by + bh / 2, Theme.MAGENTA, 12, true);
        if (!enabled) Assets.drawIcon(g, "lock", bx + bw - 34, by + (bh - 18) / 2, 18, Theme.TEXT_3);
        // chevron
        if (hv > 0.05 && enabled) Assets.drawIcon(g, "next", bx + bw - 34 + slide * 0.4, by + (bh - 18) / 2, 18, Theme.a(accent, hv));
    }

    private void focusRing(Graphics2D g, double bx, double by, double bw, double bh, double cut) {
        g.setStroke(Draw.stroke(2));
        g.setColor(Theme.a(Color.WHITE, 0.8 * focusAnim));
        g.draw(Draw.chamfer(bx - 4, by - 4, bw + 8, bh + 8, cut + 3));
    }

    static Color lighten(Color c, double k) {
        return new Color((int) Math.min(255, c.getRed() + (255 - c.getRed()) * k), (int) Math.min(255, c.getGreen() + (255 - c.getGreen()) * k),
            (int) Math.min(255, c.getBlue() + (255 - c.getBlue()) * k));
    }
}
