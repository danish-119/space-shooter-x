package com.spaceshooterx.data;

import java.awt.Color;
import java.util.List;

/** The five campaign sectors. Each has four stages; the fourth is the boss. */
public enum Sector {
    KEPLER("Kepler Belt", "The outer mining belt where the Xyrr first broke through.", "bg_kepler", "kepler", "#ffb03c",
        List.of(EnemyKind.SCOUT, EnemyKind.RAIDER, EnemyKind.DART, EnemyKind.GUNSHIP),
        List.of(Hazard.ASTEROIDS), BossKind.IRONCLAD,
        new String[] { "Belt Patrol", "Rock Runners", "Ambush at Kepler-9", "Ironclad" }),
    CRIMSON("Crimson Nebula", "A blood-red nebula seeded with Xyrr minefields.", "bg_crimson", "crimson", "#ff4a6a",
        List.of(EnemyKind.SCOUT, EnemyKind.RAIDER, EnemyKind.DART, EnemyKind.MINELAYER, EnemyKind.GUNSHIP),
        List.of(Hazard.MINEFIELD), BossKind.HIVE_QUEEN,
        new String[] { "Red Shift", "Mine Sweeper", "The Brood Nest", "Hive Queen" }),
    ION("Ion Expanse", "Endless storms and the Xyrr's long-range lancers.", "bg_ion", "ion", "#3ef2ff",
        List.of(EnemyKind.RAIDER, EnemyKind.LANCER, EnemyKind.WARDEN, EnemyKind.DART, EnemyKind.GUNSHIP),
        List.of(Hazard.ION_STORM), BossKind.STORMCALLER,
        new String[] { "Static Front", "Lightning Run", "Eye of the Storm", "Stormcaller" }),
    HORIZON("Event Horizon", "The edge of a captive black hole. Space itself pulls at your hull.", "bg_horizon", "horizon", "#c05aff",
        List.of(EnemyKind.SCOUT, EnemyKind.RAIDER, EnemyKind.CARRIER, EnemyKind.WARDEN, EnemyKind.LANCER, EnemyKind.MINELAYER),
        List.of(Hazard.GRAVITY_WELL), BossKind.SINGULARITY,
        new String[] { "Tidal Drift", "Carrier Group", "Point of No Return", "Singularity" }),
    RIFT("The Rift", "The shattered heart of Xyrr space. Everything they have is waiting.", "bg_rift", "rift", "#ff7a2a",
        List.of(EnemyKind.RAIDER, EnemyKind.GUNSHIP, EnemyKind.DART, EnemyKind.LANCER, EnemyKind.CARRIER, EnemyKind.WARDEN, EnemyKind.MINELAYER),
        List.of(Hazard.ASTEROIDS, Hazard.ION_STORM), BossKind.OMEGA,
        new String[] { "Breach", "Molten Gauntlet", "Citadel Approach", "Omega Core" });

    public static final int STAGES = 4;

    public final String title;
    public final String blurb;
    public final String background;
    public final String planet;
    public final Color color;
    public final List<EnemyKind> roster;
    public final List<Hazard> hazards;
    public final BossKind boss;
    public final String[] stageNames;

    Sector(String title, String blurb, String background, String planet, String color, List<EnemyKind> roster,
           List<Hazard> hazards, BossKind boss, String[] stageNames) {
        this.title = title;
        this.blurb = blurb;
        this.background = background;
        this.planet = planet;
        this.color = Color.decode(color);
        this.roster = roster;
        this.hazards = hazards;
        this.boss = boss;
        this.stageNames = stageNames;
    }
}
