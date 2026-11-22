package com.spaceshooterx.gfx;

import java.awt.*;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * The game's visual language: one palette and one type system shared by every screen.
 *
 * Palette: deep-space navy backgrounds, cyan as the primary interactive colour, magenta as the
 * accent, amber for currency, violet for experience, green / red for good / bad states.
 */
public final class Theme {
    private Theme() { }

    // backgrounds and surfaces
    public static final Color BG = new Color(0x05070F);
    public static final Color BG_2 = new Color(0x0A1024);
    public static final Color PANEL = new Color(12, 19, 40, 214);
    public static final Color PANEL_HI = new Color(22, 34, 66, 230);
    public static final Color PANEL_EDGE = new Color(0x2B3F70);
    public static final Color SCRIM = new Color(2, 4, 10, 190);

    // brand
    public static final Color CYAN = new Color(0x3EF2FF);
    public static final Color CYAN_DIM = new Color(0x1C8FA8);
    public static final Color MAGENTA = new Color(0xFF3D8B);
    public static final Color VIOLET = new Color(0x8F6BFF);
    public static final Color AMBER = new Color(0xFFC247);
    public static final Color GREEN = new Color(0x4DFF9A);
    public static final Color RED = new Color(0xFF4D5E);
    public static final Color ORANGE = new Color(0xFF8A3A);
    public static final Color BLUE = new Color(0x3EA8FF);

    // text
    public static final Color TEXT = new Color(0xE8F1FF);
    public static final Color TEXT_2 = new Color(0xA9B8DA);
    public static final Color TEXT_3 = new Color(0x6A7AA2);
    public static final Color TEXT_DARK = new Color(0x050912);

    // ------------------------------------------------------------------ fonts

    public enum Face {
        DISPLAY("/fonts/Audiowide-Regular.ttf"),
        BOLD("/fonts/Rajdhani-Bold.ttf"),
        SEMI("/fonts/Rajdhani-SemiBold.ttf"),
        MEDIUM("/fonts/Rajdhani-Medium.ttf");

        final String path;
        Font base;

        Face(String path) { this.path = path; }
    }

    private static final Map<Long, Font> CACHE = new HashMap<>();

    /** Loads the bundled fonts; falls back to a sans-serif if a file is missing. */
    public static synchronized void loadFonts() {
        for (Face f : Face.values()) {
            if (f.base != null) continue;
            try (InputStream in = Theme.class.getResourceAsStream(f.path)) {
                if (in == null) throw new IllegalStateException("missing " + f.path);
                f.base = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (Exception e) {
                System.err.println("[theme] font fallback for " + f + ": " + e.getMessage());
                f.base = new Font(Font.SANS_SERIF, f == Face.MEDIUM ? Font.PLAIN : Font.BOLD, 12);
            }
        }
    }

    public static Font font(Face face, float size) {
        long key = ((long) face.ordinal() << 32) | Float.floatToIntBits(size);
        Font f = CACHE.get(key);
        if (f == null) {
            if (face.base == null) loadFonts();
            f = face.base.deriveFont(size);
            CACHE.put(key, f);
        }
        return f;
    }

    public static Font display(float size) { return font(Face.DISPLAY, size); }
    public static Font bold(float size) { return font(Face.BOLD, size); }
    public static Font semi(float size) { return font(Face.SEMI, size); }
    public static Font medium(float size) { return font(Face.MEDIUM, size); }

    // ------------------------------------------------------------------ alpha-colour cache

    private static final Color[][] ALPHA = new Color[64][];
    private static final Map<Integer, Integer> ALPHA_INDEX = new HashMap<>();

    /** Same colour with alpha 0..1, from a small cache so per-frame UI drawing does not allocate. */
    public static synchronized Color a(Color c, double alpha) {
        int rgb = c.getRGB() & 0xFFFFFF;
        Integer idx = ALPHA_INDEX.get(rgb);
        if (idx == null) {
            if (ALPHA_INDEX.size() >= ALPHA.length) return Images.alpha(c, alpha);
            idx = ALPHA_INDEX.size();
            ALPHA_INDEX.put(rgb, idx);
            Color[] steps = new Color[33];
            for (int i = 0; i <= 32; i++) steps[i] = new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.min(255, i * 8));
            ALPHA[idx] = steps;
        }
        int step = (int) Math.round(Math.max(0, Math.min(1, alpha)) * 32);
        return ALPHA[idx][step];
    }
}
