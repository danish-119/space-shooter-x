package com.spaceshooterx.gfx;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/**
 * Projectile sprites, drawn procedurally (vector shapes + baked glow) once at load time.
 * Enemy projectiles use warm colours with a white core so they always read against the cool backdrops;
 * the high-contrast set adds a dark rim for players who need it.
 */
public final class BulletArt {
    private BulletArt() { }

    // player styles
    public static final int PULSE = 0, SCATTER = 1, PLASMA = 2, SEEKER = 3, MISSILE = 4;
    // enemy styles
    public static final int ORB = 10, ORB_BIG = 11, NEEDLE = 12, ORB_BLUE = 13, ORB_VIOLET = 14, ORB_PINK = 15, SHRAPNEL = 16;

    private static final Sprite[] PLAYER = new Sprite[5];
    private static final Sprite[] ENEMY = new Sprite[7];
    private static final Sprite[] ENEMY_HC = new Sprite[7];
    private static Color pulseColor;

    public static synchronized void build(Color pulse, Color scatter, Color plasma, Color seeker) {
        pulseColor = pulse;
        PLAYER[PULSE] = capsule(6, 24, pulse, 6);
        PLAYER[SCATTER] = diamond(10, 16, scatter, 5);
        PLAYER[PLASMA] = orb(20, plasma, Color.WHITE, 8, false);
        PLAYER[SEEKER] = missile(8, 18, seeker, 5);
        PLAYER[MISSILE] = missile(10, 22, new Color(255, 200, 120), 6);
        for (int hc = 0; hc < 2; hc++) {
            boolean h = hc == 1;
            Sprite[] t = h ? ENEMY_HC : ENEMY;
            t[ORB - 10] = orb(14, h ? new Color(255, 230, 0) : new Color(255, 90, 50), Color.WHITE, 6, h);
            t[ORB_BIG - 10] = orb(28, h ? new Color(255, 230, 0) : new Color(255, 60, 70), Color.WHITE, 9, h);
            t[NEEDLE - 10] = capsuleEnemy(7, 22, h ? new Color(255, 230, 0) : new Color(255, 70, 150), h);
            t[ORB_BLUE - 10] = orb(16, h ? new Color(255, 230, 0) : new Color(80, 190, 255), Color.WHITE, 6, h);
            t[ORB_VIOLET - 10] = orb(16, h ? new Color(255, 230, 0) : new Color(200, 90, 255), Color.WHITE, 6, h);
            t[ORB_PINK - 10] = orb(16, h ? new Color(255, 230, 0) : new Color(255, 61, 139), Color.WHITE, 6, h);
            t[SHRAPNEL - 10] = diamondEnemy(8, 12, h ? new Color(255, 230, 0) : new Color(255, 150, 60), h);
        }
    }

    public static boolean built() { return PLAYER[0] != null; }

    public static Sprite player(int style) { return PLAYER[style]; }

    public static Sprite enemy(int style, boolean highContrast) { return (highContrast ? ENEMY_HC : ENEMY)[style - 10]; }

    public static Color pulseColor() { return pulseColor; }

    // ------------------------------------------------------------------ shape painters

    private interface Painter { void paint(Graphics2D g, double w, double h); }

    private static Sprite make(double w, double h, int glow, Color glowColor, Painter p) {
        int pw = Assets.px(w), ph = Assets.px(h);
        BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Images.quality(g);
        g.scale(pw / w, ph / h);
        p.paint(g, w, h);
        g.dispose();
        BufferedImage out = Images.withGlow(img, Assets.px(glow), glowColor, 0.9f);
        return new Sprite(out, w + glow * 2, h + glow * 2);
    }

    private static Sprite capsule(double w, double h, Color c, int glow) {
        return make(w, h, glow, c, (g, W, H) -> {
            g.setPaint(new GradientPaint(0, 0, Color.WHITE, 0, (float) H, c));
            g.fill(new RoundRectangle2D.Double(0, 0, W, H, W, W));
            g.setColor(Color.WHITE);
            g.fill(new RoundRectangle2D.Double(W * 0.3, 1, W * 0.4, H * 0.7, W * 0.4, W * 0.4));
        });
    }

    private static Sprite capsuleEnemy(double w, double h, Color c, boolean hc) {
        return make(w, h, 5, c, (g, W, H) -> {
            g.setColor(hc ? Color.BLACK : c);
            g.fill(new RoundRectangle2D.Double(0, 0, W, H, W, W));
            g.setColor(hc ? c : Color.WHITE);
            g.fill(new RoundRectangle2D.Double(W * 0.22, H * 0.1, W * 0.56, H * 0.8, W * 0.5, W * 0.5));
        });
    }

    private static Sprite diamond(double w, double h, Color c, int glow) {
        return make(w, h, glow, c, (g, W, H) -> {
            Path2D p = new Path2D.Double();
            p.moveTo(W / 2, 0); p.lineTo(W, H * 0.45); p.lineTo(W / 2, H); p.lineTo(0, H * 0.45); p.closePath();
            g.setColor(c);
            g.fill(p);
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(W * 0.3, H * 0.25, W * 0.4, H * 0.4));
        });
    }

    private static Sprite diamondEnemy(double w, double h, Color c, boolean hc) {
        return make(w, h, 4, c, (g, W, H) -> {
            Path2D p = new Path2D.Double();
            p.moveTo(W / 2, 0); p.lineTo(W, H * 0.5); p.lineTo(W / 2, H); p.lineTo(0, H * 0.5); p.closePath();
            g.setColor(hc ? Color.BLACK : c);
            g.fill(p);
            g.setColor(hc ? c : Color.WHITE);
            g.fill(new Ellipse2D.Double(W * 0.28, H * 0.28, W * 0.44, H * 0.44));
        });
    }

    private static Sprite orb(double d, Color c, Color core, int glow, boolean hc) {
        return make(d, d, glow, c, (g, W, H) -> {
            if (hc) {
                g.setColor(Color.BLACK);
                g.fill(new Ellipse2D.Double(0, 0, W, H));
                g.setColor(c);
                g.fill(new Ellipse2D.Double(W * 0.14, H * 0.14, W * 0.72, H * 0.72));
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(W * 0.34, H * 0.34, W * 0.32, H * 0.32));
                return;
            }
            g.setPaint(new RadialGradientPaint(new Point2D.Double(W / 2, H / 2), (float) (W / 2),
                new float[] { 0f, 0.45f, 1f }, new Color[] { core, c, c.darker() }));
            g.fill(new Ellipse2D.Double(0, 0, W, H));
        });
    }

    private static Sprite missile(double w, double h, Color c, int glow) {
        return make(w, h, glow, c, (g, W, H) -> {
            Path2D p = new Path2D.Double();
            p.moveTo(W / 2, 0); p.lineTo(W, H * 0.35); p.lineTo(W, H); p.lineTo(0, H); p.lineTo(0, H * 0.35); p.closePath();
            g.setColor(new Color(230, 240, 255));
            g.fill(p);
            g.setColor(c);
            g.fill(new Rectangle2D.Double(0, H * 0.55, W, H * 0.2));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(W * 0.25, H * 0.82, W * 0.5, H * 0.18));
        });
    }
}
