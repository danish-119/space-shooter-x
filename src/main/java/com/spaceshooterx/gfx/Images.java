package com.spaceshooterx.gfx;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/** Image helpers: accelerated image creation, glow halos and tinting. */
public final class Images {
    private Images() { }

    private static final GraphicsConfiguration GC = findConfig();

    private static GraphicsConfiguration findConfig() {
        if (GraphicsEnvironment.isHeadless()) return null;
        try {
            return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        } catch (Throwable t) {
            return null;
        }
    }

    /** True when Java2D runs on a GPU pipeline (Direct3D or OpenGL); false on the software (GDI) renderer. */
    public static boolean accelerated() {
        if (GC == null) return false;
        String n = GC.getClass().getName();
        return n.contains("D3D") || n.contains("WGL") || n.contains("OGL") || n.contains("GLX") || n.contains("CGL");
    }

    public static String pipelineName() {
        if (GC == null) return "headless";
        String n = GC.getClass().getName();
        if (n.contains("D3D")) return "Direct3D";
        if (n.contains("WGL") || n.contains("OGL")) return "OpenGL";
        return "Software";
    }

    /**
     * A translucent image in the screen's native pixel format, so Java2D can keep a cached copy in video
     * memory (a "managed image"). Falls back to premultiplied ARGB when headless.
     */
    public static BufferedImage translucent(int w, int h) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        if (GC != null) return GC.createCompatibleImage(w, h, Transparency.TRANSLUCENT);
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    public static BufferedImage opaque(int w, int h) {
        w = Math.max(1, w);
        h = Math.max(1, h);
        if (GC != null) return GC.createCompatibleImage(w, h, Transparency.OPAQUE);
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    }

    public static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }

    /** Copies any image into plain non-premultiplied ARGB for pixel work. */
    public static BufferedImage toArgb(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    /** Re-uploads an ARGB image into an accelerated translucent image. */
    public static BufferedImage accelerate(BufferedImage src) {
        BufferedImage out = translucent(src.getWidth(), src.getHeight());
        Graphics2D g = out.createGraphics();
        g.setComposite(AlphaComposite.Src);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    /**
     * Returns the image padded by {@code radius} on every side with a soft coloured halo of its silhouette
     * behind it. Done once at load time, so glows cost nothing per frame.
     */
    public static BufferedImage withGlow(BufferedImage src, int radius, Color color, float strength) {
        int w = src.getWidth() + radius * 2, h = src.getHeight() + radius * 2;
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D mg = mask.createGraphics();
        mg.drawImage(src, radius, radius, null);
        mg.dispose();
        int[] px = ((DataBufferInt) mask.getRaster().getDataBuffer()).getData();
        int[] alpha = new int[px.length];
        for (int i = 0; i < px.length; i++) alpha[i] = px[i] >>> 24;
        boxBlurAlpha(alpha, w, h, Math.max(1, radius / 2));
        boxBlurAlpha(alpha, w, h, Math.max(1, radius / 2));
        boxBlurAlpha(alpha, w, h, Math.max(1, radius / 3));
        int rgb = color.getRGB() & 0xFFFFFF;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] o = ((DataBufferInt) out.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < o.length; i++) {
            int a = Math.min(255, (int) (alpha[i] * strength));
            o[i] = (a << 24) | rgb;
        }
        Graphics2D g = out.createGraphics();
        g.drawImage(src, radius, radius, null);
        g.dispose();
        return accelerate(out);
    }

    /** Separable box blur over an alpha channel, in place. */
    public static void boxBlurAlpha(int[] a, int w, int h, int r) {
        int[] tmp = new int[Math.max(w, h)];
        int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w, sum = 0;
            for (int i = -r; i <= r; i++) sum += a[row + Math.max(0, Math.min(w - 1, i))];
            for (int x = 0; x < w; x++) {
                tmp[x] = sum / div;
                int add = Math.min(w - 1, x + r + 1), sub = Math.max(0, x - r);
                sum += a[row + add] - a[row + sub];
            }
            System.arraycopy(tmp, 0, a, row, w);
        }
        for (int x = 0; x < w; x++) {
            int sum = 0;
            for (int i = -r; i <= r; i++) sum += a[Math.max(0, Math.min(h - 1, i)) * w + x];
            for (int y = 0; y < h; y++) {
                tmp[y] = sum / div;
                int add = Math.min(h - 1, y + r + 1), sub = Math.max(0, y - r);
                sum += a[add * w + x] - a[sub * w + x];
            }
            for (int y = 0; y < h; y++) a[y * w + x] = tmp[y];
        }
    }

    /** Recolours every pixel to {@code color}, keeping alpha. Used for hit-flash silhouettes. */
    public static BufferedImage silhouette(BufferedImage src, Color color) {
        BufferedImage argb = toArgb(src);
        int[] px = ((DataBufferInt) argb.getRaster().getDataBuffer()).getData();
        int rgb = color.getRGB() & 0xFFFFFF;
        for (int i = 0; i < px.length; i++) px[i] = (px[i] & 0xFF000000) | rgb;
        return accelerate(argb);
    }

    /** A soft radial glow dot: bright core fading to transparent. */
    public static BufferedImage glowDot(int size, Color color, float core) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        int[] px = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
        float c = size / 2f;
        int r = color.getRed(), g = color.getGreen(), b = color.getBlue();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5f - c) / c, dy = (y + 0.5f - c) / c;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d >= 1f) continue;
                float a = (1f - d);
                a = a * a;
                float white = Math.max(0, (core - d) / Math.max(core, 0.001f));
                int rr = (int) (r + (255 - r) * white), gg = (int) (g + (255 - g) * white), bb = (int) (b + (255 - b) * white);
                int aa = (int) (a * 255);
                px[y * size + x] = (aa << 24) | (rr << 16) | (gg << 8) | bb;
            }
        }
        return accelerate(img);
    }

    public static Color alpha(Color c, double a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.max(0, Math.min(255, a * 255)));
    }

    public static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
            (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t), (int) (a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    public static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }
}
