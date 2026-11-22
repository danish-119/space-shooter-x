package com.spaceshooterx.game;

import com.spaceshooterx.data.*;
import com.spaceshooterx.save.Profile;

/**
 * The final stats of the ship that flies a mission: hull type + equipped weapon + every shop upgrade.
 * This is the single place where purchases turn into gameplay numbers.
 */
public final class Loadout {
    public final ShipType ship;
    public final Skin skin;
    public final WeaponType weapon;
    public final int weaponLevel;
    public final double hullMax, shieldMax, shieldRegen, speed, fireRateMul, damageMul;
    public final int startPower, bombs, missileLevel;
    public final double abilityCooldown, magnetRadius, salvageMul;

    public Loadout(ShipType ship, Skin skin, WeaponType weapon, int weaponLevel, int[] upgradeLevels) {
        this.ship = ship;
        this.skin = skin;
        this.weapon = weapon;
        this.weaponLevel = weaponLevel;
        int hull = upgradeLevels[Upgrade.HULL.ordinal()];
        int shield = upgradeLevels[Upgrade.SHIELD.ordinal()];
        int engine = upgradeLevels[Upgrade.ENGINE.ordinal()];
        int reactor = upgradeLevels[Upgrade.REACTOR.ordinal()];
        int core = upgradeLevels[Upgrade.ABILITY_CORE.ordinal()];
        int bay = upgradeLevels[Upgrade.BOMB_BAY.ordinal()];
        int magnet = upgradeLevels[Upgrade.MAGNET.ordinal()];
        int salvage = upgradeLevels[Upgrade.SALVAGE.ordinal()];
        this.missileLevel = upgradeLevels[Upgrade.MISSILE_POD.ordinal()];
        this.hullMax = ship.hull * (1 + 0.12 * hull);
        this.shieldMax = ship.shield * (1 + 0.15 * shield);
        this.shieldRegen = shieldMax * 0.22 * (1 + 0.10 * shield);
        this.speed = ship.speed * (1 + 0.06 * engine);
        this.fireRateMul = ship.fireRate * (1 + 0.07 * reactor);
        this.damageMul = ship.damage * WeaponType.levelDamage(weaponLevel);
        this.startPower = WeaponType.startPower(weaponLevel);
        this.bombs = 2 + bay;
        this.abilityCooldown = ship.ability.cooldown * (1 - 0.12 * core);
        this.magnetRadius = 110 * (1 + 0.45 * magnet);
        this.salvageMul = 1 + 0.12 * salvage;
    }

    public static Loadout from(Profile p) { return from(p, p.ship(), p.weapon()); }

    /** Loadout for a specific hull and weapon (used by the hangar to preview stats before equipping). */
    public static Loadout from(Profile p, ShipType ship, WeaponType weapon) {
        int[] ups = new int[Upgrade.values().length];
        for (Upgrade u : Upgrade.values()) ups[u.ordinal()] = p.upgrade(u);
        return new Loadout(ship, p.skin(ship), weapon, p.weaponLevel(weapon), ups);
    }

    /** Rough damage-per-second figure for UI comparisons (full power, all shots hitting). */
    public double dps(int power) {
        double shots = switch (weapon) {
            case PULSE -> power >= 5 ? 6 : power;
            case SCATTER -> (1 + power * 2) * 0.55;  // not every pellet connects
            case PLASMA -> (power >= 5 ? 1.6 : 1 + (power - 1) * 0.18) * (1 + Math.min(3, power / 2) * 0.5) + (power >= 3 ? 0.7 : 0);
            case SEEKER -> switch (power) { case 1 -> 1; case 2, 3 -> 2; case 4 -> 3; default -> 4; };
        };
        return weapon.damage * damageMul * shots / (weapon.interval / fireRateMul);
    }
}
