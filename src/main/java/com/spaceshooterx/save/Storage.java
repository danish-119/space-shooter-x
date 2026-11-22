package com.spaceshooterx.save;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

/**
 * Crash-safe key/value files in the user's data folder.
 *
 * Saves go to a temp file first and are then atomically moved over the real file; the previous good
 * copy is kept as {@code .bak} and used automatically if the main file is ever unreadable.
 */
public final class Storage {
    private Storage() { }

    private static Path dir;

    public static synchronized Path dir() {
        if (dir == null) {
            String override = System.getProperty("ssx.profileDir");
            if (override != null && !override.isBlank()) {
                dir = Paths.get(override);
            } else {
                String appData = System.getenv("APPDATA");
                dir = appData != null ? Paths.get(appData, "SpaceShooterX") : Paths.get(System.getProperty("user.home"), ".spaceshooterx");
            }
            try {
                Files.createDirectories(dir);
            } catch (IOException e) {
                System.err.println("[storage] cannot create " + dir + ": " + e.getMessage());
            }
        }
        return dir;
    }

    public static Properties load(String name) {
        Path main = dir().resolve(name), bak = dir().resolve(name + ".bak");
        Properties p = read(main);
        if (p == null) {
            p = read(bak);
            if (p != null) System.err.println("[storage] recovered " + name + " from backup");
        }
        return p != null ? p : new Properties();
    }

    private static Properties read(Path file) {
        if (!Files.isRegularFile(file)) return null;
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            Properties p = new Properties();
            p.load(r);
            if (!"1".equals(p.getProperty("_ok"))) return null; // truncated / foreign file
            return p;
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[storage] unreadable " + file + ": " + e.getMessage());
            return null;
        }
    }

    public static synchronized boolean save(String name, Properties p) {
        Path main = dir().resolve(name), bak = dir().resolve(name + ".bak"), tmp = dir().resolve(name + ".tmp");
        try {
            p.setProperty("_ok", "1");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                p.store(w, "Space Shooter X - do not edit while the game is running");
            }
            if (Files.exists(main)) Files.copy(main, bak, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(tmp, main, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, main, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            System.err.println("[storage] save failed for " + name + ": " + e.getMessage());
            return false;
        }
    }

    public static void delete(String name) {
        try {
            Files.deleteIfExists(dir().resolve(name));
            Files.deleteIfExists(dir().resolve(name + ".bak"));
        } catch (IOException e) {
            System.err.println("[storage] delete failed for " + name + ": " + e.getMessage());
        }
    }

    // typed getters with defensive parsing
    public static int getInt(Properties p, String k, int def) {
        try { return Integer.parseInt(p.getProperty(k, "").trim()); } catch (NumberFormatException e) { return def; }
    }

    public static long getLong(Properties p, String k, long def) {
        try { return Long.parseLong(p.getProperty(k, "").trim()); } catch (NumberFormatException e) { return def; }
    }

    public static double getDouble(Properties p, String k, double def) {
        try {
            double v = Double.parseDouble(p.getProperty(k, "").trim());
            return Double.isFinite(v) ? v : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static boolean getBool(Properties p, String k, boolean def) {
        String v = p.getProperty(k);
        return v == null ? def : v.trim().equalsIgnoreCase("true");
    }
}
