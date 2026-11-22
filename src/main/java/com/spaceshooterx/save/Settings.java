package com.spaceshooterx.save;

import com.spaceshooterx.core.Difficulty;
import com.spaceshooterx.engine.Action;

import java.awt.event.KeyEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/** Player preferences. Persisted to {@code settings.properties} and applied immediately when changed. */
public final class Settings {
    public static final String FILE = "settings.properties";

    public enum Quality {
        LOW("Low"), MEDIUM("Medium"), HIGH("High");
        public final String label;
        Quality(String label) { this.label = label; }
    }

    public enum Shake {
        OFF("Off", 0), REDUCED("Reduced", 0.45), FULL("Full", 1);
        public final String label;
        public final double scale;
        Shake(String label, double scale) { this.label = label; this.scale = scale; }
    }

    public double masterVolume = 0.8;
    public double musicVolume = 0.6;
    public double sfxVolume = 0.85;
    public boolean fullscreen = false;

    public enum Renderer {
        OPENGL("Accelerated (OpenGL)"), DEFAULT("Compatibility");
        public final String label;
        Renderer(String label) { this.label = label; }
    }

    /** Graphics pipeline, applied at the next launch. */
    public Renderer renderer = Renderer.OPENGL;
    /** Render at 30 fps (simulation stays at 60 Hz) for low-end laptops and battery saving. */
    public boolean fps30 = false;
    /** Set once the game has measured performance and picked a quality level automatically. */
    public boolean qualityAutoChecked = false;
    public Quality quality = Quality.HIGH;
    public boolean showFps = false;
    public Shake shake = Shake.FULL;
    public boolean reduceFlashes = false;
    public boolean damageNumbers = true;
    public boolean autoFire = false;
    public boolean mouseControl = false;
    /** Controller rumble on hits, bombs and explosions. */
    public boolean vibration = true;
    public boolean highContrastBullets = false;
    public Difficulty difficulty = Difficulty.PILOT;
    private final Map<Action, int[]> bindings = new EnumMap<>(Action.class);

    public Settings() { resetBindings(); }

    public void resetBindings() {
        for (Action a : Action.values()) bindings.put(a, new int[] { a.defaultPrimary, a.defaultSecondary });
    }

    public int[] keys(Action a) { return bindings.get(a); }

    /** Binds {@code code} to slot {@code slot} of {@code action}, removing it from any other action. */
    public void bind(Action action, int slot, int code) {
        if (code != KeyEvent.VK_UNDEFINED) {
            for (int[] k : bindings.values()) {
                for (int i = 0; i < k.length; i++) if (k[i] == code) k[i] = KeyEvent.VK_UNDEFINED;
            }
        }
        bindings.get(action)[slot] = code;
    }

    public static Settings load() {
        Properties p = Storage.load(FILE);
        Settings s = new Settings();
        s.masterVolume = clamp01(Storage.getDouble(p, "masterVolume", s.masterVolume));
        s.musicVolume = clamp01(Storage.getDouble(p, "musicVolume", s.musicVolume));
        s.sfxVolume = clamp01(Storage.getDouble(p, "sfxVolume", s.sfxVolume));
        s.fullscreen = Storage.getBool(p, "fullscreen", s.fullscreen);
        s.renderer = parse(Renderer.class, p.getProperty("renderer"), s.renderer);
        s.fps30 = Storage.getBool(p, "fps30", s.fps30);
        s.qualityAutoChecked = Storage.getBool(p, "qualityAutoChecked", s.qualityAutoChecked);
        s.quality = parse(Quality.class, p.getProperty("quality"), s.quality);
        s.showFps = Storage.getBool(p, "showFps", s.showFps);
        s.shake = parse(Shake.class, p.getProperty("shake"), s.shake);
        s.reduceFlashes = Storage.getBool(p, "reduceFlashes", s.reduceFlashes);
        s.damageNumbers = Storage.getBool(p, "damageNumbers", s.damageNumbers);
        s.autoFire = Storage.getBool(p, "autoFire", s.autoFire);
        s.mouseControl = Storage.getBool(p, "mouseControl", s.mouseControl);
        s.vibration = Storage.getBool(p, "vibration", s.vibration);
        s.highContrastBullets = Storage.getBool(p, "highContrastBullets", s.highContrastBullets);
        s.difficulty = Difficulty.byId(p.getProperty("difficulty", "PILOT"));
        for (Action a : Action.values()) {
            int k0 = Storage.getInt(p, "key." + a.name() + ".0", a.defaultPrimary);
            int k1 = Storage.getInt(p, "key." + a.name() + ".1", a.defaultSecondary);
            s.bindings.put(a, new int[] { k0, k1 });
        }
        // a pause key is mandatory: restore the default if the player unbound both slots
        int[] pause = s.bindings.get(Action.PAUSE);
        if (pause[0] == KeyEvent.VK_UNDEFINED && pause[1] == KeyEvent.VK_UNDEFINED) pause[0] = KeyEvent.VK_ESCAPE;
        return s;
    }

    public boolean save() {
        Properties p = new Properties();
        p.setProperty("masterVolume", String.valueOf(masterVolume));
        p.setProperty("musicVolume", String.valueOf(musicVolume));
        p.setProperty("sfxVolume", String.valueOf(sfxVolume));
        p.setProperty("fullscreen", String.valueOf(fullscreen));
        p.setProperty("renderer", renderer.name());
        p.setProperty("fps30", String.valueOf(fps30));
        p.setProperty("qualityAutoChecked", String.valueOf(qualityAutoChecked));
        p.setProperty("quality", quality.name());
        p.setProperty("showFps", String.valueOf(showFps));
        p.setProperty("shake", shake.name());
        p.setProperty("reduceFlashes", String.valueOf(reduceFlashes));
        p.setProperty("damageNumbers", String.valueOf(damageNumbers));
        p.setProperty("autoFire", String.valueOf(autoFire));
        p.setProperty("mouseControl", String.valueOf(mouseControl));
        p.setProperty("vibration", String.valueOf(vibration));
        p.setProperty("highContrastBullets", String.valueOf(highContrastBullets));
        p.setProperty("difficulty", difficulty.name());
        bindings.forEach((a, k) -> {
            p.setProperty("key." + a.name() + ".0", String.valueOf(k[0]));
            p.setProperty("key." + a.name() + ".1", String.valueOf(k[1]));
        });
        return Storage.save(FILE, p);
    }

    private static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }

    private static <E extends Enum<E>> E parse(Class<E> t, String v, E def) {
        if (v == null) return def;
        try { return Enum.valueOf(t, v); } catch (IllegalArgumentException e) { return def; }
    }
}
