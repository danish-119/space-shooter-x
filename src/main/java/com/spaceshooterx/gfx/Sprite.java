package com.spaceshooterx.gfx;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/**
 * A pre-rendered image (or flipbook) with a logical size in virtual pixels. The pixel resolution matches
 * the display scale, so drawing at the logical size maps 1:1 to screen pixels.
 */
public final class Sprite {
    public final BufferedImage[] frames;
    /** Logical size, including any baked glow padding. */
    public final double w, h;
    /** Flipbook playback rate. */
    public final double fps;

    private static final AffineTransform TMP = new AffineTransform();

    public Sprite(BufferedImage[] frames, double w, double h, double fps) {
        this.frames = frames;
        this.w = w;
        this.h = h;
        this.fps = fps;
    }

    public Sprite(BufferedImage img, double w, double h) {
        this(new BufferedImage[] { img }, w, h, 0);
    }

    public boolean animated() { return frames.length > 1; }

    public BufferedImage frame(double time) {
        if (frames.length == 1) return frames[0];
        int i = (int) Math.floor(time * fps) % frames.length;
        return frames[i < 0 ? i + frames.length : i];
    }

    /** Frame for a one-shot animation at {@code progress} 0..1. */
    public BufferedImage frameAt(double progress) {
        int i = (int) Math.min(frames.length - 1, Math.max(0, Math.floor(progress * frames.length)));
        return frames[i];
    }

    /** Draws centered at (cx, cy). */
    public void draw(Graphics2D g, double cx, double cy, double time) {
        g.drawImage(frame(time), (int) Math.round(cx - w / 2), (int) Math.round(cy - h / 2), (int) Math.round(w), (int) Math.round(h), null);
    }

    public void draw(Graphics2D g, double cx, double cy) { draw(g, cx, cy, 0); }

    /** Draws centered with rotation (radians) and uniform scale. */
    public void draw(Graphics2D g, BufferedImage img, double cx, double cy, double angle, double scale) {
        if (angle == 0 && scale == 1) {
            g.drawImage(img, (int) Math.round(cx - w / 2), (int) Math.round(cy - h / 2), (int) Math.round(w), (int) Math.round(h), null);
            return;
        }
        AffineTransform saved = g.getTransform();
        TMP.setTransform(saved);
        TMP.translate(cx, cy);
        if (angle != 0) TMP.rotate(angle);
        TMP.scale(scale * w / img.getWidth(), scale * h / img.getHeight());
        TMP.translate(-img.getWidth() / 2.0, -img.getHeight() / 2.0);
        g.setTransform(TMP);
        g.drawImage(img, 0, 0, null);
        g.setTransform(saved);
    }

    public void draw(Graphics2D g, double cx, double cy, double time, double angle, double scale) {
        draw(g, frame(time), cx, cy, angle, scale);
    }

    /** Draws with a uniform alpha. */
    public void drawAlpha(Graphics2D g, double cx, double cy, double time, double angle, double scale, float alpha) {
        if (alpha <= 0.003f) return;
        Composite c = g.getComposite();
        if (alpha < 0.997f) g.setComposite(Alpha.get(alpha));
        draw(g, frame(time), cx, cy, angle, scale);
        g.setComposite(c);
    }

    /** Draws fitted into a box (keeps aspect). */
    public void drawFit(Graphics2D g, double x, double y, double bw, double bh, double time) {
        double s = Math.min(bw / w, bh / h);
        draw(g, frame(time), x + bw / 2, y + bh / 2, 0, s);
    }

    /** Cached AlphaComposite instances (64 levels) so drawing never allocates. */
    public static final class Alpha {
        private static final AlphaComposite[] LEVELS = new AlphaComposite[65];
        static {
            for (int i = 0; i <= 64; i++) LEVELS[i] = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, i / 64f);
        }
        public static AlphaComposite get(double a) {
            int i = (int) Math.round(Math.max(0, Math.min(1, a)) * 64);
            return LEVELS[i];
        }
    }
}
