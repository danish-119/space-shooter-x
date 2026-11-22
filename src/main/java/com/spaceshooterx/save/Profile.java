package com.spaceshooterx.save;

import com.spaceshooterx.data.*;

import java.time.LocalDate;
import java.util.*;

/**
 * Everything the player has earned: credits, experience, owned items, equipment, campaign stars,
 * achievements, lifetime statistics and the Survival leaderboard. Persisted to {@code profile.properties}.
 */
public final class Profile {
    public static final String FILE = "profile.properties";
    private static final int VERSION = 1;

    // statistic keys
    public static final String KILLS = "kills";
    public static final String ASTEROIDS = "asteroids";
    public static final String BOMBS = "bombs";
    public static final String CREDITS_EARNED = "creditsEarned";
    public static final String SHOTS = "shots";
    public static final String HITS = "hits";
    public static final String DEATHS = "deaths";
    public static final String STAGES_CLEARED = "stagesCleared";
    public static final String PLAY_SECONDS = "playSeconds";
    public static final String BEST_MULTIPLIER = "bestMultiplier";
    public static final String BEST_CHAIN = "bestChain";
    public static final String FLAWLESS = "flawless";
    public static final String CLOSE_CALLS = "closeCalls";
    public static final String ACE_CLEARS = "aceClears";
    public static final String SURVIVAL_BEST_WAVE = "survivalBestWave";
    public static final String HIGH_SCORE = "highScore";
    public static final String SKIN_FLIGHTS = "skinFlights";
    public static final String PICKUPS = "pickups";
    public static final String ABILITIES = "abilities";
    public static final String RUNS = "runs";

    private int credits;
    private long xp;
    private final EnumSet<ShipType> ownedShips = EnumSet.of(ShipType.VANGUARD);
    private final EnumSet<WeaponType> ownedWeapons = EnumSet.of(WeaponType.PULSE);
    private final EnumMap<WeaponType, Integer> weaponLevels = new EnumMap<>(WeaponType.class);
    private final EnumMap<Upgrade, Integer> upgrades = new EnumMap<>(Upgrade.class);
    private final EnumSet<Skin> ownedSkins = EnumSet.of(Skin.STANDARD);
    private final EnumMap<ShipType, Skin> equippedSkins = new EnumMap<>(ShipType.class);
    private ShipType ship = ShipType.VANGUARD;
    private WeaponType weapon = WeaponType.PULSE;
    private final int[] stars = new int[StageDef.COUNT];
    private final boolean[] cleared = new boolean[StageDef.COUNT];
    private final EnumSet<Achievement> achievements = EnumSet.noneOf(Achievement.class);
    private final Map<String, Long> stats = new HashMap<>();
    private final List<ScoreEntry> leaderboard = new ArrayList<>();
    private boolean seenTutorial;

    public record ScoreEntry(long score, int wave, String ship, String date) { }

    // ------------------------------------------------------------------ persistence

    public static Profile load() {
        Properties p = Storage.load(FILE);
        Profile pr = new Profile();
        pr.credits = Math.max(0, Storage.getInt(p, "credits", 0));
        pr.xp = Math.max(0, Storage.getLong(p, "xp", 0));
        readSet(p, "ships", ShipType.class, pr.ownedShips);
        pr.ownedShips.add(ShipType.VANGUARD);
        readSet(p, "weapons", WeaponType.class, pr.ownedWeapons);
        pr.ownedWeapons.add(WeaponType.PULSE);
        readSet(p, "skins", Skin.class, pr.ownedSkins);
        pr.ownedSkins.add(Skin.STANDARD);
        readSet(p, "achievements", Achievement.class, pr.achievements);
        for (WeaponType w : WeaponType.values()) {
            pr.weaponLevels.put(w, clamp(Storage.getInt(p, "weaponLevel." + w.name(), 1), 1, WeaponType.MAX_LEVEL));
        }
        for (Upgrade u : Upgrade.values()) {
            pr.upgrades.put(u, clamp(Storage.getInt(p, "upgrade." + u.name(), 0), 0, u.maxLevel));
        }
        for (ShipType s : ShipType.values()) {
            Skin sk = Skin.byId(p.getProperty("skin." + s.name(), "STANDARD"));
            pr.equippedSkins.put(s, pr.ownedSkins.contains(sk) ? sk : Skin.STANDARD);
        }
        pr.ship = ShipType.byId(p.getProperty("ship", "VANGUARD"));
        if (!pr.ownedShips.contains(pr.ship)) pr.ship = ShipType.VANGUARD;
        pr.weapon = WeaponType.byId(p.getProperty("weapon", "PULSE"));
        if (!pr.ownedWeapons.contains(pr.weapon)) pr.weapon = WeaponType.PULSE;
        for (int i = 0; i < StageDef.COUNT; i++) {
            pr.stars[i] = clamp(Storage.getInt(p, "stars." + i, 0), 0, 3);
            pr.cleared[i] = Storage.getBool(p, "cleared." + i, pr.stars[i] > 0);
        }
        for (String k : p.stringPropertyNames()) {
            if (k.startsWith("stat.")) pr.stats.put(k.substring(5), Math.max(0, Storage.getLong(p, k, 0)));
        }
        for (int i = 0; i < 10; i++) {
            String v = p.getProperty("board." + i);
            if (v == null) continue;
            String[] parts = v.split("\\|");
            if (parts.length == 4) {
                try {
                    pr.leaderboard.add(new ScoreEntry(Long.parseLong(parts[0]), Integer.parseInt(parts[1]), parts[2], parts[3]));
                } catch (NumberFormatException ignored) { }
            }
        }
        pr.seenTutorial = Storage.getBool(p, "seenTutorial", false);
        return pr;
    }

    public synchronized boolean save() {
        Properties p = new Properties();
        p.setProperty("version", String.valueOf(VERSION));
        p.setProperty("credits", String.valueOf(credits));
        p.setProperty("xp", String.valueOf(xp));
        p.setProperty("ships", join(ownedShips));
        p.setProperty("weapons", join(ownedWeapons));
        p.setProperty("skins", join(ownedSkins));
        p.setProperty("achievements", join(achievements));
        weaponLevels.forEach((w, l) -> p.setProperty("weaponLevel." + w.name(), String.valueOf(l)));
        upgrades.forEach((u, l) -> p.setProperty("upgrade." + u.name(), String.valueOf(l)));
        equippedSkins.forEach((s, k) -> p.setProperty("skin." + s.name(), k.name()));
        p.setProperty("ship", ship.name());
        p.setProperty("weapon", weapon.name());
        for (int i = 0; i < StageDef.COUNT; i++) {
            p.setProperty("stars." + i, String.valueOf(stars[i]));
            p.setProperty("cleared." + i, String.valueOf(cleared[i]));
        }
        stats.forEach((k, v) -> p.setProperty("stat." + k, String.valueOf(v)));
        for (int i = 0; i < leaderboard.size(); i++) {
            ScoreEntry e = leaderboard.get(i);
            p.setProperty("board." + i, e.score + "|" + e.wave + "|" + e.ship + "|" + e.date);
        }
        p.setProperty("seenTutorial", String.valueOf(seenTutorial));
        return Storage.save(FILE, p);
    }

    public static void wipe() { Storage.delete(FILE); }

    /** Erases everything in place (the live object is shared by every screen) and saves the blank profile. */
    public synchronized void reset() {
        credits = 0;
        xp = 0;
        ownedShips.clear(); ownedShips.add(ShipType.VANGUARD);
        ownedWeapons.clear(); ownedWeapons.add(WeaponType.PULSE);
        weaponLevels.clear();
        upgrades.clear();
        ownedSkins.clear(); ownedSkins.add(Skin.STANDARD);
        equippedSkins.clear();
        ship = ShipType.VANGUARD;
        weapon = WeaponType.PULSE;
        java.util.Arrays.fill(stars, 0);
        java.util.Arrays.fill(cleared, false);
        achievements.clear();
        stats.clear();
        leaderboard.clear();
        seenTutorial = false;
        wipe();
        save();
    }

    private static <E extends Enum<E>> void readSet(Properties p, String key, Class<E> type, Set<E> into) {
        String v = p.getProperty(key, "");
        for (String s : v.split(",")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            try { into.add(Enum.valueOf(type, s)); } catch (IllegalArgumentException ignored) { }
        }
    }

    private static String join(Collection<? extends Enum<?>> c) {
        StringJoiner j = new StringJoiner(",");
        for (Enum<?> e : c) j.add(e.name());
        return j.toString();
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    // ------------------------------------------------------------------ currency and experience

    public int credits() { return credits; }

    public boolean canAfford(int price) { return credits >= price; }

    public boolean spend(int price) {
        if (price < 0 || credits < price) return false;
        credits -= price;
        return true;
    }

    /** Adds credits earned through play (counts toward the Collector / Tycoon achievements). */
    public void earn(int amount) {
        if (amount <= 0) return;
        credits += amount;
        addStat(CREDITS_EARNED, amount);
    }

    /** Adds credits from rewards that should not count as "earned in play" twice. */
    public void grant(int amount) { if (amount > 0) credits += amount; }

    public long xp() { return xp; }

    /** Experience needed to go from level {@code lvl} to {@code lvl + 1}. */
    public static long xpForLevel(int lvl) { return 400 + 260L * (lvl - 1) + 18L * (lvl - 1) * (lvl - 1); }

    public int level() {
        int lvl = 1;
        long rest = xp;
        while (lvl < 50 && rest >= xpForLevel(lvl)) {
            rest -= xpForLevel(lvl);
            lvl++;
        }
        return lvl;
    }

    /** Experience gathered inside the current level. */
    public long xpIntoLevel() {
        int lvl = 1;
        long rest = xp;
        while (lvl < 50 && rest >= xpForLevel(lvl)) {
            rest -= xpForLevel(lvl);
            lvl++;
        }
        return rest;
    }

    /** Adds experience and returns how many levels were gained. Each new level pays a credit bonus. */
    public int addXp(long amount) {
        int before = level();
        xp += Math.max(0, amount);
        int gained = level() - before;
        for (int i = 1; i <= gained; i++) grant(250 + (before + i) * 50);
        return gained;
    }

    public static int levelUpBonus(int newLevel) { return 250 + newLevel * 50; }

    // ------------------------------------------------------------------ ownership and equipment

    public boolean owns(ShipType s) { return ownedShips.contains(s); }
    public boolean owns(WeaponType w) { return ownedWeapons.contains(w); }
    public boolean owns(Skin s) { return ownedSkins.contains(s); }
    public void unlock(ShipType s) { ownedShips.add(s); }
    public void unlock(WeaponType w) { ownedWeapons.add(w); }
    public void unlock(Skin s) { ownedSkins.add(s); }
    public int ownedShipCount() { return ownedShips.size(); }
    public int ownedWeaponCount() { return ownedWeapons.size(); }

    public int weaponLevel(WeaponType w) { return weaponLevels.getOrDefault(w, 1); }
    public void setWeaponLevel(WeaponType w, int l) { weaponLevels.put(w, clamp(l, 1, WeaponType.MAX_LEVEL)); }

    public int upgrade(Upgrade u) { return upgrades.getOrDefault(u, 0); }
    public void setUpgrade(Upgrade u, int l) { upgrades.put(u, clamp(l, 0, u.maxLevel)); }

    public boolean anyUpgradeMaxed() {
        for (Upgrade u : Upgrade.values()) if (upgrade(u) >= u.maxLevel) return true;
        for (WeaponType w : WeaponType.values()) if (owns(w) && weaponLevel(w) >= WeaponType.MAX_LEVEL) return true;
        return false;
    }

    public ShipType ship() { return ship; }
    public void setShip(ShipType s) { if (owns(s)) ship = s; }
    public WeaponType weapon() { return weapon; }
    public void setWeapon(WeaponType w) { if (owns(w)) weapon = w; }
    public Skin skin(ShipType s) { return equippedSkins.getOrDefault(s, Skin.STANDARD); }
    public void setSkin(ShipType s, Skin k) { if (owns(k)) equippedSkins.put(s, k); }

    // ------------------------------------------------------------------ campaign

    public int stars(int stage) { return stars[stage]; }

    public boolean cleared(int stage) { return cleared[stage]; }

    public int totalStars() {
        int t = 0;
        for (int s : stars) t += s;
        return t;
    }

    public int sectorStars(Sector sector) {
        int t = 0;
        for (int i = 0; i < Sector.STAGES; i++) t += stars[sector.ordinal() * Sector.STAGES + i];
        return t;
    }

    /** Records a stage clear; returns the number of newly earned stars. */
    public int recordClear(int stage, int earnedStars) {
        int before = stars[stage];
        stars[stage] = Math.max(before, clamp(earnedStars, 1, 3));
        cleared[stage] = true;
        return stars[stage] - before;
    }

    public boolean unlocked(int stage) { return stage == 0 || cleared[stage - 1]; }

    public boolean sectorUnlocked(Sector s) { return unlocked(s.ordinal() * Sector.STAGES); }

    /** First stage not yet cleared (or the last stage when everything is done). */
    public int nextStage() {
        for (int i = 0; i < StageDef.COUNT; i++) if (!cleared[i]) return i;
        return StageDef.COUNT - 1;
    }

    public boolean survivalUnlocked() { return cleared[Sector.STAGES - 1]; }

    // ------------------------------------------------------------------ achievements

    public boolean has(Achievement a) { return achievements.contains(a); }

    public int achievementCount() { return achievements.size(); }

    /** Grants every achievement whose target is now met. Returns the newly unlocked ones (rewards paid). */
    public List<Achievement> checkAchievements() {
        List<Achievement> fresh = new ArrayList<>();
        boolean again = true;
        while (again) { // granting credits can complete further credit achievements in the same pass
            again = false;
            for (Achievement a : Achievement.values()) {
                if (achievements.contains(a)) continue;
                if (a.progress(this) >= a.target) {
                    achievements.add(a);
                    fresh.add(a);
                    grant(a.reward);
                    for (Skin s : Skin.values()) if (s.unlockedBy == a) ownedSkins.add(s);
                    again = true;
                }
            }
        }
        return fresh;
    }

    // ------------------------------------------------------------------ statistics

    public long stat(String key) { return stats.getOrDefault(key, 0L); }

    public void addStat(String key, long amount) { stats.merge(key, amount, Long::sum); }

    public void maxStat(String key, long value) { stats.merge(key, value, Math::max); }

    public List<ScoreEntry> leaderboard() { return Collections.unmodifiableList(leaderboard); }

    /** Inserts a Survival result; returns its rank (0-based) or -1 when it did not make the top 10. */
    public int submitScore(long score, int wave, ShipType s) {
        ScoreEntry e = new ScoreEntry(score, wave, s.title, LocalDate.now().toString());
        leaderboard.add(e);
        leaderboard.sort(Comparator.comparingLong(ScoreEntry::score).reversed());
        while (leaderboard.size() > 10) leaderboard.remove(leaderboard.size() - 1);
        return leaderboard.indexOf(e);
    }

    public boolean seenTutorial() { return seenTutorial; }
    public void setSeenTutorial(boolean v) { seenTutorial = v; }
}
