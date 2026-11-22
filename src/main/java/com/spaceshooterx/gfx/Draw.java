package com.spaceshooterx.gfx;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Shared UI drawing primitives. Every screen is built from these, so they all look like one product. */
public final class Draw {
    private Draw() { }

    public static final int LEFT = 0, CENTER = 1, RIGHT = 2;

    private static final BasicStroke[] STROKES = new BasicStroke[13];
    static {
        for (int i = 0; i < STROKES.length; i++) STROKES[i] = new BasicStroke(i * 0.5f + 0.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    /** Cached round stroke, width 0.5..6.5 in 0.5 steps. */
    public static BasicStroke stroke(double w) {
        int i = (int) Math.round(w * 2) - 1;
        return STROKES[Math.max(0, Math.min(STROKES.length - 1, i))];
    }

    // ------------------------------------------------------------------ shapes

    /** Rectangle with the top-left and bottom-right corners cut: the signature panel shape. */
    public static Path2D chamfer(double x, double y, double w, double h, double cut) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x + cut, y);
        p.lineTo(x + w, y);
        p.lineTo(x + w, y + h - cut);
        p.lineTo(x + w - cut, y + h);
        p.lineTo(x, y + h);
        p.lineTo(x, y + cut);
        p.closePath();
        return p;
    }

    /**
     * The standard glass panel: dark translucent fill with a soft vertical gradient, a thin edge, an accent
     * bar along the top and two corner brackets.
     */
    public static void panel(Graphics2D g, double x, double y, double w, double h, Color accent) {
        panel(g, x, y, w, h, accent, 1.0);
    }

    private static final Map<String, Sprite> PANELS = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Sprite> e) { return size() > 220; }
    };

    /**
     * Panels are drawn once into a bitmap (anti-aliased vector shapes and gradients are the slowest thing Java2D
     * does) and blitted afterwards, which keeps menus and the HUD cheap on every graphics pipeline.
     */
    public static void panel(Graphics2D g, double x, double y, double w, double h, Color accent, double alpha) {
        if (w < 4 || h < 4) return;
        int iw = (int) Math.round(w), ih = (int) Math.round(h);
        String key = iw + "x" + ih + ":" + (accent == null ? 0 : accent.getRGB());
        Sprite sp;
        synchronized (PANELS) {
            sp = PANELS.get(key);
            if (sp == null) {
                double s = Assets.scale();
                int pad = 3;
                BufferedImage img = Images.translucent((int) Math.ceil((iw + pad * 2) * s), (int) Math.ceil((ih + pad * 2) * s));
                Graphics2D pg = img.createGraphics();
                Images.quality(pg);
                pg.scale(s, s);
                panelShape(pg, pad, pad, iw, ih, accent, 1);
                pg.dispose();
                sp = new Sprite(img, iw + pad * 2, ih + pad * 2);
                PANELS.put(key, sp);
            }
        }
        Composite c = g.getComposite();
        if (alpha < 0.997) g.setComposite(Sprite.Alpha.get(alpha));
        g.drawImage(sp.frames[0], (int) Math.round(x - 3), (int) Math.round(y - 3), (int) Math.round(sp.w), (int) Math.round(sp.h), null);
        g.setComposite(c);
    }

    /** Vector version of the panel (used to build the cached bitmaps). */
    public static void panelShape(Graphics2D g, double x, double y, double w, double h, Color accent, double alpha) {
        double cut = Math.min(18, Math.min(w, h) * 0.18);
        Shape s = chamfer(x, y, w, h, cut);
        Composite c = g.getComposite();
        if (alpha < 1) g.setComposite(Sprite.Alpha.get(alpha));
        g.setPaint(new GradientPaint((float) x, (float) y, Theme.PANEL_HI, (float) x, (float) (y + h), Theme.PANEL));
        g.fill(s);
        g.setStroke(stroke(1.2));
        g.setColor(Theme.a(Theme.PANEL_EDGE, 0.9));
        g.draw(s);
        if (accent != null) {
            g.setColor(accent);
            g.fill(new Rectangle2D.Double(x + cut + 6, y - 1, Math.min(90, w * 0.3), 3));
            g.setStroke(stroke(2));
            double b = 14;
            g.draw(new Line2D.Double(x + w - b, y + 4, x + w - 4, y + 4));
            g.draw(new Line2D.Double(x + w - 4, y + 4, x + w - 4, y + 4 + b));
            g.draw(new Line2D.Double(x + 4, y + h - 4 - b, x + 4, y + h - 4));
            g.draw(new Line2D.Double(x + 4, y + h - 4, x + 4 + b, y + h - 4));
        }
        g.setComposite(c);
    }

    /** A subtle inset well (used inside panels for lists and stats). */
    public static void well(Graphics2D g, double x, double y, double w, double h) {
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, 10, 10);
        g.setColor(Theme.a(Color.BLACK, 0.28));
        g.fill(r);
        g.setStroke(stroke(1));
        g.setColor(Theme.a(Theme.PANEL_EDGE, 0.55));
        g.draw(r);
    }

    public static void scrim(Graphics2D g, double alpha, int w, int h) {
        g.setColor(Theme.a(Theme.SCRIM, alpha * (Theme.SCRIM.getAlpha() / 255.0)));
        g.fillRect(-20, -20, w + 40, h + 40);
    }

    public static void divider(Graphics2D g, double x, double y, double w, Color c) {
        g.setPaint(new LinearGradientPaint((float) x, 0, (float) (x + w), 0, new float[] { 0, 0.5f, 1 },
            new Color[] { Theme.a(c, 0), Theme.a(c, 0.6), Theme.a(c, 0) }));
        g.fill(new Rectangle2D.Double(x, y, w, 1.2));
    }

    // ------------------------------------------------------------------ text

    public static double width(Graphics2D g, String s, Font f) {
        return f.getStringBounds(s, g.getFontRenderContext()).getWidth();
    }

    /** Draws text at a baseline with alignment. Returns the drawn width. */
    public static double text(Graphics2D g, String s, Font f, Color c, double x, double y, int align) {
        g.setFont(f);
        double w = width(g, s, f);
        double dx = align == CENTER ? -w / 2 : (align == RIGHT ? -w : 0);
        g.setColor(c);
        g.drawString(s, (float) (x + dx), (float) y);
        return w;
    }

    /** Text vertically centred on {@code cy}. */
    public static double textMid(Graphics2D g, String s, Font f, Color c, double x, double cy, int align) {
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics(f);
        double base = cy + (fm.getAscent() - fm.getDescent()) / 2.0;
        return text(g, s, f, c, x, base, align);
    }

    /** Text with a 2px drop shadow for legibility over busy backgrounds. */
    public static void shadowText(Graphics2D g, String s, Font f, Color c, double x, double y, int align) {
        text(g, s, f, Theme.a(Color.BLACK, 0.65), x + 1.5, y + 2, align);
        text(g, s, f, c, x, y, align);
    }

    /** Letter-spaced text (used for small caps labels). */
    public static double spaced(Graphics2D g, String s, Font f, Color c, double x, double y, double spacing, int align) {
        g.setFont(f);
        double total = 0;
        for (int i = 0; i < s.length(); i++) total += width(g, String.valueOf(s.charAt(i)), f) + (i < s.length() - 1 ? spacing : 0);
        double cx = align == CENTER ? x - total / 2 : (align == RIGHT ? x - total : x);
        g.setColor(c);
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            g.drawString(ch, (float) cx, (float) y);
            cx += width(g, ch, f) + spacing;
        }
        return total;
    }

    public static List<String> wrap(Graphics2D g, String text, Font f, double maxW) {
        List<String> lines = new ArrayList<>();
        for (String para : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String trial = line.length() == 0 ? word : line + " " + word;
                if (width(g, trial, f) > maxW && line.length() > 0) {
                    lines.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(trial);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    /** Draws wrapped paragraph text; returns the y after the last line. */
    public static double paragraph(Graphics2D g, String text, Font f, Color c, double x, double y, double maxW, double lineH) {
        for (String l : wrap(g, text, f, maxW)) {
            text(g, l, f, c, x, y, LEFT);
            y += lineH;
        }
        return y;
    }

    // ------------------------------------------------------------------ glowing title text (cached bitmaps)

    private static final Map<String, Sprite> GLOW_TEXT = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Sprite> e) { return size() > 96; }
    };

    /**
     * Big text with a soft coloured bloom behind it. Rendered once to an image (blur is expensive) and cached,
     * so use it for titles and banners, not for numbers that change every frame.
     */
    public static synchronized Sprite glowText(String s, Font f, Color fill, Color glow, int radius) {
        String key = s + "|" + f.getFontName() + f.getSize2D() + "|" + fill.getRGB() + "|" + glow.getRGB() + "|" + radius;
        Sprite sp = GLOW_TEXT.get(key);
        if (sp != null) return sp;
        double scale = Assets.scale();
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pg = probe.createGraphics();
        Images.quality(pg);
        Font big = f.deriveFont((float) (f.getSize2D() * scale));
        FontMetrics fm = pg.getFontMetrics(big);
        int w = fm.stringWidth(s) + 4, h = fm.getAscent() + fm.getDescent();
        pg.dispose();
        BufferedImage img = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Images.quality(g);
        g.setFont(big);
        g.setColor(fill);
        g.drawString(s, 2, fm.getAscent());
        g.dispose();
        BufferedImage out = radius > 0 ? Images.withGlow(img, (int) Math.round(radius * scale), glow, 1.15f) : Images.accelerate(img);
        sp = new Sprite(out, out.getWidth() / scale, out.getHeight() / scale);
        GLOW_TEXT.put(key, sp);
        return sp;
    }

    // ------------------------------------------------------------------ meters and widgets

    /** Rounded progress bar with a gradient fill and a bright leading edge. */
    public static void bar(Graphics2D g, double x, double y, double w, double h, double frac, Color c, Color c2) {
        frac = Math.max(0, Math.min(1, frac));
        RoundRectangle2D bg = new RoundRectangle2D.Double(x, y, w, h, h, h);
        g.setColor(Theme.a(Color.BLACK, 0.45));
        g.fill(bg);
        if (frac > 0) {
            double fw = Math.max(h, w * frac);
            g.setPaint(new GradientPaint((float) x, 0, c2 != null ? c2 : c.darker(), (float) (x + fw), 0, c));
            g.fill(new RoundRectangle2D.Double(x, y, fw, h, h, h));
            g.setColor(Theme.a(Color.WHITE, 0.35));
            g.fill(new RoundRectangle2D.Double(x + 2, y + 1, Math.max(0, fw - 4), Math.max(1, h * 0.35), h * 0.35, h * 0.35));
        }
        g.setStroke(stroke(1));
        g.setColor(Theme.a(Theme.PANEL_EDGE, 0.8));
        g.draw(bg);
    }

    /** Segmented level pips (e.g. upgrade level 3/5). */
    public static void pips(Graphics2D g, double x, double y, int count, int filled, double size, Color on) {
        for (int i = 0; i < count; i++) {
            Shape p = chamfer(x + i * (size * 1.9 + 3), y, size * 1.9, size, size * 0.4);
            if (i < filled) {
                g.setColor(on);
                g.fill(p);
            } else {
                g.setColor(Theme.a(Color.BLACK, 0.4));
                g.fill(p);
                g.setStroke(stroke(1));
                g.setColor(Theme.a(on, 0.35));
                g.draw(p);
            }
        }
    }

    /** Three campaign stars. */
    public static void stars(Graphics2D g, double cx, double y, int size, int filled) {
        double gap = size * 1.15;
        for (int i = 0; i < 3; i++) {
            double x = cx + (i - 1) * gap - size / 2.0;
            boolean on = i < filled;
            Assets.drawIcon(g, on ? "star" : "star_empty", x, y, size, on ? Theme.AMBER : Theme.a(Theme.TEXT_3, 0.9));
        }
    }

    /** Width {@link #keycap} would use for this label, without drawing. */
    public static double keycapWidth(Graphics2D g, String label, double h) {
        return Math.max(h, width(g, label, Theme.bold((float) (h * 0.6))) + h * 0.6);
    }

    /** A keyboard key cap with a label. Returns its width. */

    public static double keycap(Graphics2D g, String label, double x, double cy, double h) {
        Font f = Theme.bold((float) (h * 0.6));
        double w = Math.max(h, width(g, label, f) + h * 0.6);
        RoundRectangle2D r = new RoundRectangle2D.Double(x, cy - h / 2, w, h, 6, 6);
        g.setColor(Theme.a(Theme.TEXT, 0.12));
        g.fill(r);
        g.setColor(Theme.a(Theme.TEXT, 0.06));
        g.fill(new RoundRectangle2D.Double(x, cy + h / 2 - 3, w, 3, 3, 3));
        g.setStroke(stroke(1));
        g.setColor(Theme.a(Theme.TEXT_2, 0.6));
        g.draw(r);
        textMid(g, label, f, Theme.TEXT, x + w / 2, cy, CENTER);
        return w;
    }

    /** Credits amount with the currency icon. Returns total width. */
    public static double credits(Graphics2D g, long amount, double x, double cy, float size, int align, Color color) {
        String s = String.format("%,d", amount);
        Font f = Theme.bold(size);
        int is = Math.round(size * 0.95f);
        double w = is + 6 + width(g, s, f);
        double sx = align == CENTER ? x - w / 2 : (align == RIGHT ? x - w : x);
        Assets.drawIcon(g, "credits", sx, cy - is / 2.0, is, color);
        textMid(g, s, f, color, sx + is + 6, cy, LEFT);
        return w;
    }

    /** Circular progress ring (cooldowns). */
    public static void ring(Graphics2D g, double cx, double cy, double r, double frac, Color c, double width) {
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Theme.a(Color.BLACK, 0.45));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        if (frac > 0) {
            g.setColor(c);
            g.draw(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, 90, -360 * Math.min(1, frac), Arc2D.OPEN));
        }
    }

    /** Small rounded tag / badge with text. Returns its width. */
    public static double tag(Graphics2D g, String s, double x, double cy, Color c, float size, boolean filled) {
        Font f = Theme.bold(size);
        double w = width(g, s, f) + size * 1.1, h = size * 1.45;
        RoundRectangle2D r = new RoundRectangle2D.Double(x, cy - h / 2, w, h, h, h);
        g.setColor(filled ? c : Theme.a(c, 0.14));
        g.fill(r);
        if (!filled) {
            g.setStroke(stroke(1));
            g.setColor(Theme.a(c, 0.7));
            g.draw(r);
        }
        textMid(g, s, f, filled ? Theme.TEXT_DARK : c, x + w / 2, cy, CENTER);
        return w;
    }

    /** Stat row: label on the left, a bar in the middle and the value on the right. */
    public static void statBar(Graphics2D g, String label, double frac, double compareFrac, String value, double x, double y,
                               double w, Color c) {
        text(g, label, Theme.semi(15), Theme.TEXT_2, x, y + 5, LEFT);
        double bx = x + 110, bw = w - 110 - 60;
        bar(g, bx, y - 4, bw, 9, frac, c, null);
        if (compareFrac >= 0 && Math.abs(compareFrac - frac) > 0.005) {
            double lo = Math.min(frac, compareFrac), hi = Math.max(frac, compareFrac);
            g.setColor(Theme.a(compareFrac > frac ? Theme.GREEN : Theme.RED, 0.85));
            g.fill(new Rectangle2D.Double(bx + bw * lo, y - 4, Math.max(2, bw * (hi - lo)), 9));
        }
        text(g, value, Theme.bold(15), Theme.TEXT, x + w, y + 5, RIGHT);
    }
}
