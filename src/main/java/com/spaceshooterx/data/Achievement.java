package com.spaceshooterx.data;

import com.spaceshooterx.save.Profile;

/** Unlockable achievements. Each reads its progress from the profile's lifetime statistics. */
public enum Achievement {
    FIRST_BLOOD("First Blood", "Destroy your first Xyrr ship.", "target", 100, 1),
    CENTURION("Centurion", "Destroy 100 enemy ships.", "target", 300, 100),
    EXTERMINATOR("Exterminator", "Destroy 1,000 enemy ships.", "skull", 1000, 1000),
    ANNIHILATOR("Annihilator", "Destroy 5,000 enemy ships.", "skull", 3000, 5000),
    IRONCLAD_DOWN("Iron Breaker", "Defeat the Ironclad.", "trophy", 500, 1),
    QUEEN_DOWN("Queen Slayer", "Defeat the Hive Queen.", "trophy", 750, 1),
    STORM_DOWN("Storm Breaker", "Defeat the Stormcaller.", "trophy", 1000, 1),
    SINGULARITY_DOWN("Escape Velocity", "Defeat the Singularity.", "trophy", 1250, 1),
    OMEGA_DOWN("Savior of the Belt", "Destroy the Omega Core. Unlocks the Void Walker skin.", "trophy", 2500, 1),
    UNTOUCHABLE("Untouchable", "Clear a stage without taking hull damage.", "shield", 600, 1),
    CLOSE_CALL("Close Call", "Clear a stage with less than 10% hull left.", "hull", 300, 1),
    MULTIPLIER("Maximum Multiplier", "Reach the x8 score multiplier.", "xp", 400, 8),
    CHAIN_50("Chain Reaction", "Build a 50-kill combo chain.", "ability", 800, 50),
    DEMOLITION("Demolition Expert", "Destroy 150 asteroids.", "damage", 400, 150),
    BOMBARDIER("Bombardier", "Detonate 25 Nova bombs.", "bomb", 300, 25),
    COLLECTOR("Collector", "Earn 10,000 credits in total.", "credits", 500, 10_000),
    TYCOON("Tycoon", "Earn 100,000 credits in total.", "credits", 2000, 100_000),
    FLEET_ADMIRAL("Fleet Admiral", "Own all six ships.", "hangar", 2500, 6),
    ARSENAL("Arsenal", "Own all four primary weapons.", "weapon", 1500, 4),
    MAXED("Fully Upgraded", "Max out any ship system.", "settings", 800, 1),
    STARGAZER("Stargazer", "Earn 30 campaign stars.", "star", 1000, 30),
    PERFECTIONIST("Perfectionist", "Earn all 60 campaign stars. Unlocks the Prism skin.", "star", 5000, 60),
    SURVIVOR("Survivor", "Reach wave 10 in Survival.", "survival", 600, 10),
    ENDURANCE("Endurance", "Reach wave 25 in Survival.", "survival", 2000, 25),
    VETERAN_PILOT("Veteran Pilot", "Reach pilot level 10.", "xp", 700, 10),
    LEGEND("Living Legend", "Reach pilot level 25.", "xp", 2500, 25),
    FASHIONISTA("Fresh Paint", "Fly a mission with a custom skin.", "skin", 200, 1),
    ACE("Ace of Aces", "Clear any stage on Ace difficulty.", "warning", 1000, 1);

    public final String title;
    public final String description;
    public final String icon;
    public final int reward;
    public final long target;

    Achievement(String title, String description, String icon, int reward, long target) {
        this.title = title;
        this.description = description;
        this.icon = icon;
        this.reward = reward;
        this.target = target;
    }

    /** Current progress toward {@link #target}, read from the profile. */
    public long progress(Profile p) {
        return switch (this) {
            case FIRST_BLOOD, CENTURION, EXTERMINATOR, ANNIHILATOR -> p.stat(Profile.KILLS);
            case IRONCLAD_DOWN -> p.stat("boss." + BossKind.IRONCLAD.name());
            case QUEEN_DOWN -> p.stat("boss." + BossKind.HIVE_QUEEN.name());
            case STORM_DOWN -> p.stat("boss." + BossKind.STORMCALLER.name());
            case SINGULARITY_DOWN -> p.stat("boss." + BossKind.SINGULARITY.name());
            case OMEGA_DOWN -> p.stat("boss." + BossKind.OMEGA.name());
            case UNTOUCHABLE -> p.stat(Profile.FLAWLESS);
            case CLOSE_CALL -> p.stat(Profile.CLOSE_CALLS);
            case MULTIPLIER -> p.stat(Profile.BEST_MULTIPLIER);
            case CHAIN_50 -> p.stat(Profile.BEST_CHAIN);
            case DEMOLITION -> p.stat(Profile.ASTEROIDS);
            case BOMBARDIER -> p.stat(Profile.BOMBS);
            case COLLECTOR, TYCOON -> p.stat(Profile.CREDITS_EARNED);
            case FLEET_ADMIRAL -> p.ownedShipCount();
            case ARSENAL -> p.ownedWeaponCount();
            case MAXED -> p.anyUpgradeMaxed() ? 1 : 0;
            case STARGAZER, PERFECTIONIST -> p.totalStars();
            case SURVIVOR, ENDURANCE -> p.stat(Profile.SURVIVAL_BEST_WAVE);
            case VETERAN_PILOT, LEGEND -> p.level();
            case FASHIONISTA -> p.stat(Profile.SKIN_FLIGHTS);
            case ACE -> p.stat(Profile.ACE_CLEARS);
        };
    }
}
