package com.spaceshooterx.gfx;

import com.spaceshooterx.data.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads the game's SVG art and turns it into ready-to-draw sprites at the current display scale.
 * Everything is created lazily and cached; {@link #warm} lists can pre-create assets during loading
 * screens so gameplay never stalls.
 */
public final class Assets {
    private Assets() { }

    /** Device pixels per virtual pixel used when rasterising. */
    private static volatile double scale = 1.0;

    private static final Map<String, String> TEXT = new ConcurrentHashMap<>();
    private static final Map<String, Svg> SVGS = new ConcurrentHashMap<>();
    private static final Map<String, Sprite> SPRITES = new ConcurrentHashMap<>();
    private static final Map<String, BufferedImage> IMAGES = new ConcurrentHashMap<>();

    public static void setScale(double s) {
        double clamped = Math.max(1.0, Math.min(2.0, s));
        if (Math.abs(clamped - scale) > 0.01) {
            scale = clamped;
            SPRITES.clear();
            IMAGES.clear();
        }
    }

    public static double scale() { return scale; }

    public static int px(double logical) { return Math.max(1, (int) Math.round(logical * scale)); }

    // ------------------------------------------------------------------ raw svg

    public static String svgText(String path) {
        return TEXT.computeIfAbsent(path, p -> {
            try (InputStream in = Assets.class.getResourceAsStream("/art/" + p + ".svg")) {
                if (in == null) throw new IllegalStateException("Missing art: " + p);
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read art " + p, e);
            }
        });
    }

    public static Svg svg(String path, Map<String, String> tokens) {
        String key = tokens == null || tokens.isEmpty() ? path : path + tokens;
        return SVGS.computeIfAbsent(key, k -> {
            String text = svgText(path);
            if (tokens != null) for (var e : tokens.entrySet()) text = text.replace(e.getKey(), e.getValue());
            return Svg.parse(text);
        });
    }

    /** Generic sprite factory: SVG -> image(s) at the display scale, optional glow halo, optional flipbook. */
    public static Sprite make(String path, Map<String, String> tokens, double logical, int glow, Color glowColor,
                              float glowStrength, int frames, double fps) {
        Svg s = svg(path, tokens);
        double aspect = s.height() / s.width();
        int pw = px(logical), ph = px(logical * aspect);
        int gpad = glow > 0 ? px(glow) : 0;
        BufferedImage[] imgs;
        if (frames > 1 && s.animated()) {
            imgs = s.frames(pw, ph, frames);
            fps = frames / s.loopDuration();
        } else {
            imgs = new BufferedImage[] { s.toImage(pw, ph) };
        }
        if (gpad > 0) {
            for (int i = 0; i < imgs.length; i++) imgs[i] = Images.withGlow(imgs[i], gpad, glowColor, glowStrength);
        }
        double lw = logical + (gpad > 0 ? 2.0 * glow : 0), lh = logical * aspect + (gpad > 0 ? 2.0 * glow : 0);
        return new Sprite(imgs, lw, lh, fps);
    }

    private static Sprite cached(String key, java.util.function.Supplier<Sprite> f) {
        Sprite s = SPRITES.get(key);
        if (s == null) {
            s = f.get();
            SPRITES.put(key, s);
        }
        return s;
    }

    // ------------------------------------------------------------------ ships

    public static Map<String, String> skinTokens(ShipType ship, Skin skin) {
        Map<String, String> t = new HashMap<>();
        t.put("{{HULL_LIGHT}}", Images.hex(skin.light(ship)));
        t.put("{{HULL}}", Images.hex(skin.mid(ship)));
        t.put("{{HULL_DARK}}", Images.hex(skin.dark(ship)));
        t.put("{{ACCENT}}", Images.hex(skin.accent(ship)));
        t.put("{{GLOW}}", Images.hex(skin.glow(ship)));
        return t;
    }

    /** Ship sprite at an arbitrary display size (gameplay uses 64). */
    public static Sprite ship(ShipType ship, Skin skin, int size) {
        return cached("ship:" + ship + ":" + skin + ":" + size, () ->
            make("ships/" + ship.svg, skinTokens(ship, skin), size, Math.max(4, size / 10), skin.glow(ship), 0.55f, 1, 0));
    }

    public static Sprite shipFlash(ShipType ship, int size) {
        return cached("shipflash:" + ship + ":" + size, () -> {
            Sprite base = ship(ship, Skin.STANDARD, size);
            return new Sprite(new BufferedImage[] { Images.silhouette(base.frames[0], Color.WHITE) }, base.w, base.h, 0);
        });
    }

    // ------------------------------------------------------------------ enemies and bosses

    private static final Color ENEMY_GLOW = new Color(255, 80, 60);

    public static Sprite enemy(EnemyKind k) {
        return cached("enemy:" + k, () -> make("enemies/" + k.svg, null, k.size, Math.max(4, k.size / 12),
            k == EnemyKind.WARDEN ? new Color(80, 180, 255) : ENEMY_GLOW, 0.45f, 16, 0));
    }

    public static Sprite enemyFlash(EnemyKind k) {
        return cached("enemyflash:" + k, () -> flash(enemy(k)));
    }

    public static Sprite boss(BossKind b) {
        return cached("boss:" + b, () -> make("bosses/" + b.svg, null, b.size, 10, bossGlow(b), 0.5f, 24, 0));
    }

    public static Sprite bossFlash(BossKind b) {
        return cached("bossflash:" + b, () -> flash(boss(b)));
    }

    public static Sprite omegaNode() {
        return cached("omeganode", () -> make("bosses/omega_node", null, 70, 6, new Color(255, 61, 139), 0.5f, 12, 0));
    }

    public static Sprite omegaNodeFlash() { return cached("omeganodeflash", () -> flash(omegaNode())); }

    private static Color bossGlow(BossKind b) {
        return switch (b) {
            case IRONCLAD -> new Color(255, 150, 60);
            case HIVE_QUEEN -> new Color(255, 80, 150);
            case STORMCALLER -> new Color(90, 200, 255);
            case SINGULARITY -> new Color(190, 90, 255);
            case OMEGA -> new Color(255, 61, 139);
        };
    }

    private static Sprite flash(Sprite base) {
        BufferedImage[] f = new BufferedImage[] { Images.silhouette(base.frames[0], Color.WHITE) };
        return new Sprite(f, base.w, base.h, 0);
    }

    // ------------------------------------------------------------------ pickups and hazards

    public static Sprite pickup(PickupKind k) {
        return cached("pickup:" + k, () -> make("pickups/" + k.svg, null, k.size, 0, null, 0, 24, 0));
    }

    public static Sprite asteroid(int variant, int size) {
        return cached("asteroid:" + variant + ":" + size, () -> make("hazards/asteroid" + (variant + 1), null, size, 0, null, 0, 1, 0));
    }

    public static Sprite mine() {
        return cached("mine", () -> make("hazards/mine", null, 40, 4, new Color(255, 90, 60), 0.4f, 16, 0));
    }

    public static Sprite explosion(int size) {
        return cached("explosion:" + size, () -> make("hazards/explosion", null, size, 0, null, 0, 18, 0));
    }

    // ------------------------------------------------------------------ backdrop

    public static Sprite planet(String name, int size) {
        return cached("planet:" + name + ":" + size, () -> make("planets/" + name, null, size, 0, null, 0, 1, 0));
    }

    /**
     * A seamless backdrop tile covering 1280 x 1920 virtual pixels. Rendered at half the display resolution:
     * nebulae are soft, so the upscale is invisible and loading is four times faster.
     */
    public static Sprite background(String name) {
        return cached("bg:" + name, () -> {
            Svg s = svg("backgrounds/" + name, null);
            // GPU pipelines scale for free: a half-resolution tile loads 4x faster. The software renderer
            // cannot afford a scaled blit every frame, so it gets a full-resolution, opaque tile instead.
            boolean full = !Images.accelerated() && !java.awt.GraphicsEnvironment.isHeadless();
            int w = full ? px(1280) : px(640), h = full ? px(1920) : px(960);
            BufferedImage img = Images.opaque(w, h);
            Graphics2D g = img.createGraphics();
            Images.quality(g);
            s.render(g, 0, 0, w, h);
            g.dispose();
            return new Sprite(img, 1280, 1920);
        });
    }

    // ------------------------------------------------------------------ logo and icons

    public static Sprite emblem(int size, boolean animated) {
        return cached("emblem:" + size + ":" + animated, () ->
            make("logo/emblem", null, size, Math.max(4, size / 14), new Color(62, 242, 255), 0.35f, animated ? 48 : 1, 0));
    }

    /** Line icon tinted with {@code color}, cached per size and colour. */
    public static BufferedImage icon(String name, int size, Color color) {
        String key = name + ":" + size + ":" + color.getRGB();
        BufferedImage img = IMAGES.get(key);
        if (img == null) {
            Svg s = svg("icons/" + name, Map.of("{{C}}", Images.hex(color)));
            img = s.toImage(px(size), px(size));
            if (color.getAlpha() < 255) img = fade(img, color.getAlpha() / 255f);
            IMAGES.put(key, img);
        }
        return img;
    }

    private static BufferedImage fade(BufferedImage src, float a) {
        BufferedImage out = Images.translucent(src.getWidth(), src.getHeight());
        Graphics2D g = out.createGraphics();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    public static void drawIcon(Graphics2D g, String name, double x, double y, int size, Color color) {
        g.drawImage(icon(name, size, color), (int) Math.round(x), (int) Math.round(y), size, size, null);
    }

    // ------------------------------------------------------------------ glow dots (particles, bullets)

    public static BufferedImage glow(Color c, int size) {
        String key = "glow:" + c.getRGB() + ":" + size;
        BufferedImage img = IMAGES.get(key);
        if (img == null) {
            img = Images.glowDot(px(size), c, 0.35f);
            IMAGES.put(key, img);
        }
        return img;
    }

    /** One named step of a loading screen. */
    public record Task(String label, Runnable work) { }

    /** Loading checklist for the boot screen: each step builds one group of assets. */
    public static java.util.List<Task> bootTasks(ShipType ship, Skin skin) {
        return java.util.List.of(
            new Task("Loading typefaces", Theme::loadFonts),
            new Task("Rendering emblem", () -> emblem(150, true)),
            new Task("Painting the nebula", () -> background("bg_menu")),
            new Task("Rendering ship hulls", () -> { for (ShipType s : ShipType.values()) ship(s, Skin.STANDARD, 64); }),
            new Task("Preparing your " + ship.title, () -> { ship(ship, skin, 64); ship(ship, skin, 260); ship(ship, skin, 220); }),
            new Task("Rendering pickups", () -> { for (PickupKind k : PickupKind.values()) pickup(k); }),
            new Task("Scanning Xyrr ships", () -> { for (EnemyKind k : EnemyKind.values()) { enemy(k); enemyFlash(k); } }),
            new Task("Mapping hazards", () -> { mine(); explosion(110); explosion(220); for (int i = 0; i < 3; i++) asteroid(i, 72); }),
            new Task("Charting the sectors", () -> { for (Sector s : Sector.values()) planet(s.planet, 90); }));
    }

    /** Everything a mission in sector {@code s} needs, as named steps for the mission loading screen. */
    public static java.util.List<Task> sectorTasks(Sector s, ShipType ship, Skin skin) {
        java.util.List<Task> t = new java.util.ArrayList<>();
        t.add(new Task("Painting " + s.title, () -> background(s.background)));
        t.add(new Task("Rendering " + s.title + " planet", () -> planet(s.planet, 260)));
        t.add(new Task("Fuelling the " + ship.title, () -> { ship(ship, skin, 64); shipFlash(ship, 64); }));
        for (EnemyKind k : s.roster) t.add(new Task("Scanning " + k.title + " signatures", () -> { enemy(k); enemyFlash(k); }));
        t.add(new Task("Locating the " + s.boss.title, () -> { boss(s.boss); bossFlash(s.boss); }));
        if (s.boss == BossKind.OMEGA) t.add(new Task("Tracking shield drones", () -> { omegaNode(); omegaNodeFlash(); }));
        if (s.hazards.contains(Hazard.ASTEROIDS)) {
            t.add(new Task("Charting the asteroid field", () -> { for (int v = 0; v < 3; v++) for (int sz : new int[] { 84, 56, 34 }) asteroid(v, sz); }));
        }
        if (s.hazards.contains(Hazard.MINEFIELD)) t.add(new Task("Sweeping for mines", Assets::mine));
        t.add(new Task("Arming weapons", () -> { explosion(110); explosion(220); for (PickupKind k : PickupKind.values()) pickup(k); }));
        return t;
    }

    /** Pre-creates everything a sector needs so the first frames of a stage never hitch. */
    public static void warmSector(Sector s) {
        for (Task t : sectorTasks(s, ShipType.VANGUARD, Skin.STANDARD)) t.work().run();
    }
}
